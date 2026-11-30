# MCP 学习笔记（结合本仓库）

> 目标：把 MCP（Model Context Protocol）从「概念」一路讲到「本仓库每一行代码具体在做什么」，让读者能够：
> 1. 知道 MCP 是什么、为什么会出现、和 OpenAI Function Calling 之类的方案有何不同；
> 2. 看得懂 MCP 的协议报文（JSON-RPC 2.0）、生命周期、capabilities；
> 3. 能从本仓库的 `ToolsMcpServer.java` 一路追到一个工具的执行细节；
> 4. 理解 Java SPI（`ServiceLoader` + `META-INF/services`）以及它在本项目的「内置工具 + 外部插件 jar」双路由中是如何工作的；
> 5. 自己动手再加一个新工具。

---

## 1. MCP 是什么

**MCP（Model Context Protocol）** 是 Anthropic 在 2024-11 公开的一套开放协议，目标是让「大模型客户端（如 Claude Desktop、IDE、Agent 框架）」与「能力提供方（Tool / Resource / Prompt 服务端）」之间用一套**统一、可发现、可组合**的接口对话。

可以把它简单理解为「给 LLM 用的 USB-C 接口」：
- 客户端不需要为每个工具/数据源单独写胶水代码；
- 服务端只要按规范暴露能力，任何兼容的 LLM 客户端都能用上。

### 1.1 它和「Function Calling」是什么关系？

| 维度 | OpenAI / Anthropic Function Calling | MCP |
| --- | --- | --- |
| **谁定义工具** | 应用代码（每次会话现场塞 schema） | 一个独立的「server」进程，长期运行、按需被发现 |
| **进程边界** | 工具实现就在应用进程里 | 工具实现在独立 server 进程（语言/技术栈解耦） |
| **传输** | HTTP API 内嵌字段 | JSON-RPC 2.0，经 stdio 或 HTTP 传输 |
| **可组合性** | 同一应用一次只挂一组 | 客户端可以同时挂多个 MCP server，能力合并 |
| **能力发现** | 写死在请求里 | `tools/list`、`resources/list`、`prompts/list` 动态拉取 |

也就是说，Function Calling 是「单次调用接口」，而 MCP 是「能力服务化协议」——它把「工具」抽出来变成一个独立、可发现、可热插拔的服务。

### 1.2 MCP 暴露的三类「能力」

1. **Tools**：可调用的函数（本仓库专注这一类）。
2. **Resources**：可读的数据/文档（URI 形式），客户端可以请求内容。
3. **Prompts**：参数化的提示词模板。

本仓库实现的是 **Tools-only** 的 MCP server，意味着 `initialize` 时只声明 `capabilities.tools`，不处理 resources / prompts。

---

## 2. MCP 的传输层与协议层

### 2.1 stdio 与 HTTP 传输

- **stdio**。客户端启动服务端子进程，双方用换行分隔 UTF-8 JSON-RPC 消息，日志走 stderr。本仓库采用 stdio。
- **旧版 HTTP+SSE**。在 [2024-11-05 版规范](https://modelcontextprotocol.io/specification/2024-11-05/basic/transports) 中，客户端通过 HTTP POST 发送消息，通过独立的 SSE 端点接收消息。
- **Streamable HTTP**。在 [2025-11-25 版规范](https://modelcontextprotocol.io/specification/2025-11-25/basic/transports) 中，单一 MCP 端点接受 POST 和 GET。对请求的 POST 响应可以是单条 JSON，也可以开启 SSE 流。

为什么本仓库选 stdio？
- 客户端（Claude Desktop / Cursor / 各类 Agent）大多就是「fork 一个本地进程，然后接管它的 stdin/stdout」；
- 不用考虑端口冲突、鉴权、CORS、TLS；
- 跨平台一致；
- 调试时 `cat requests.jsonl | java -jar tools-mcp-server.jar` 就能复现。

### 2.2 协议层：JSON-RPC 2.0

stdio 中每一行承载一条 JSON-RPC 消息，包括请求、通知和响应。响应有成功和错误两种形式。

```json
// 请求（有 id，期待响应）
{"jsonrpc":"2.0","id":1,"method":"tools/list","params":{}}

// 响应（成功）
{"jsonrpc":"2.0","id":1,"result":{...}}

// 响应（失败）
{"jsonrpc":"2.0","id":1,"error":{"code":-32601,"message":"Method not found: foo"}}

// 通知（没有 id，不期待响应）
{"jsonrpc":"2.0","method":"notifications/initialized"}
```

错误码遵循 JSON-RPC 2.0 标准：
- `-32700` Parse error（JSON 解析失败）
- `-32600` Invalid request（缺 `method` 等）
- `-32601` Method not found
- `-32603` Internal error

本仓库里这几个错误码都在 `ToolsMcpServer.handle()` 里直接落地：

```java
// ToolsMcpServer.java
case "initialize" -> initializeResult();
case "tools/list" -> toolsListResult();
case "tools/call" -> toolsCallResult(request.path("params"));
case "ping" -> objectMapper.createObjectNode();
case "notifications/initialized" -> null;          // notification: 不回响应
default -> throw new McpError(-32601, "Method not found: " + method);
```

### 2.3 生命周期：三步握手

MCP 会话标准流程：

```
Client                                   Server
  | -- initialize ----------------------> |
  | <-- result(capabilities, info) ------ |
  | -- notifications/initialized -------> |   （通知，无响应）
  |                                       |
  | -- tools/list ----------------------> |
  | <-- result([tool1, tool2, ...]) ----- |
  |                                       |
  | -- tools/call(name, arguments) -----> |
  | <-- result({content: [...]}) -------- |
  |        ……N 次工具调用……
  | -- (stdin close) -------------------->|
  |                                       |  进程退出
```

`initialize` 的关键字段（本仓库实现）：

```java
result.put("protocolVersion", "2024-11-05");
capabilities.set("tools", objectMapper.createObjectNode());  // 表明「我支持 tools 能力」
serverInfo.put("name", "tools-mcp-server");
serverInfo.put("version", "1.0.0");
```

`capabilities` 是一个**对象**：客户端凭它判断 server 提供哪些能力，对应的 key 存在就代表支持。本仓库只放了 `tools`，没有 `resources`、`prompts` 等。

---

## 3. 本仓库服务端架构走读

### 3.1 目录布局

```
backend/src/main/java/com/example/tools/
├── mcp/
│   ├── ToolsMcpServer.java        # main：JSON-RPC 路由 + I/O 循环
│   ├── ToolRegistry.java          # 工具注册表 + 外部插件 ServiceLoader
│   ├── BuiltinToolPlugins.java    # 内置工具的工厂方法
│   ├── DeveloperTools.java        # 旧版工具实现（被新插件结构吸收）
│   └── builtin/                   # 内置工具按域分包：crypto/text/network/...
└── spi/                           # 「服务提供接口」契约层
    ├── ToolPlugin.java            # 插件接口（外部 jar 也实现它）
    ├── ToolSpec.java              # name + description + JSON Schema
    ├── ToolContext.java           # 注入 ObjectMapper 等共享资源
    ├── AbstractToolPlugin.java    # 参数读取/校验帮手
    └── ToolSchemas.java           # 流式构造 JSON Schema
```

> 「`spi` 这个包名是这里 SPI 机制的入口签约层」——外部插件 jar 编译时只依赖 `com.example.tools.spi`，不需要依赖本项目的服务端实现。

### 3.2 main 循环

`ToolsMcpServer.run()` 就是一个非常朴素的「按行读 stdin → 路由 → 写 stdout」循环：

```java
while ((line = reader.readLine()) != null) {
    if (line.isBlank()) continue;
    handle(line);              // 解析 JSON-RPC 并分发
}
```

注意几个细节：
- **统一 UTF-8**：`InputStreamReader(System.in, StandardCharsets.UTF_8)`，避免不同平台默认编码踩坑。
- **去 BOM**：`stripBom()`，防止某些客户端往 stdout 写带 BOM 的首行 JSON。
- **headless**：`System.setProperty("java.awt.headless", "true")` 让进程不会因 AWT 初始化在无显示环境下挂掉（关键，stdio MCP server 必须能在没有显示器的容器里跑）。
- **通知不回响应**：`notifications/initialized` 返回 `null`，外面的 `if (id != null && result != null)` 跳过写 stdout，符合 JSON-RPC「通知没有响应」的语义。

### 3.3 `tools/list`：把每个 `ToolSpec` 平铺成 JSON

```java
for (ToolSpec spec : toolRegistry.specs()) {
    ObjectNode item = objectMapper.createObjectNode();
    item.put("name", spec.name());
    item.put("description", spec.description());
    item.set("inputSchema", spec.inputSchema());
    list.add(item);
}
```

`inputSchema` 是一段 **JSON Schema**，告诉客户端「这个工具的参数长什么样」。一个典型例子（`base32_encode`）：

```json
{
  "type": "object",
  "properties": { "input": { "type": "string" } },
  "required": ["input"],
  "additionalProperties": false
}
```

LLM 客户端通常会把这个 schema 注入到模型上下文，让模型生成符合 schema 的参数。

### 3.4 `tools/call`：调用并把结果包成 `content`

```java
text.put("text", toolRegistry.call(name, arguments, toolContext));
result.put("isError", false);   // 异常时改为 true，并把异常信息塞进 text
content.add(text);
result.set("content", content);
```

MCP 规范里，工具结果是一个 `content` 数组，可以混合 `text` / `image` / `resource` 等多种类型。本仓库目前所有工具都返回字符串（JSON 字符串或纯文本），因此只产出一个 `type=text` 的 content。

---

## 4. 工具抽象：`ToolPlugin` / `ToolSpec` / `ToolContext`

### 4.1 `ToolPlugin`——一句话契约

```java
public interface ToolPlugin {
    ToolSpec spec();
    String call(JsonNode arguments, ToolContext context) throws Exception;
}
```

- `spec()` 静态描述：名字 + 描述 + 参数 schema。
- `call()` 实际执行：拿到 `JsonNode`（Jackson 的可读 JSON）和共享 `ToolContext`，返回**字符串**（任意工具自定，本仓库通用约定是返回 JSON 字符串以便机器解析）。

这是一个**故意非常小**的接口——外部插件 jar 只要实现它，就能挂进来。

### 4.2 `ToolSpec`——一行 record

```java
public record ToolSpec(String name, String description, ObjectNode inputSchema) {}
```

`record` 让它不可变、自带 `equals/hashCode`，正好适合做注册表的 key。

### 4.3 `ToolContext`——共享依赖容器

```java
public final class ToolContext {
    private final ObjectMapper objectMapper;
    public ObjectMapper objectMapper() { ... }
    public String pretty(Object value) { ... }
}
```

目前只承载一个 `ObjectMapper`。这个设计点很重要：**任何后续要在工具间共享的依赖（HTTP client、Logger、配额服务等）都该走 `ToolContext` 注入**，不要让工具自己 new 单例——保证可测试性和可替换性。

### 4.4 `AbstractToolPlugin`——把样板代码消灭掉

每个工具如果都自己解析 `JsonNode` 会很啰嗦，所以基类提供：

```java
requiredText(args, "input")     // 必填字符串，缺了就抛 IllegalArgumentException
optionalInt(args, "limit", 10)  // 可选整数 + 默认值
optionalLong(args, "ts", 0L)
optionalBooleanValue(args, "expand", false)
optionalStringList(args, "tags")  // 兼容「数组 或 单个字符串」两种形态
clamp(value, min, max)
parseJson(context, input)       // 把字符串当 JSON 解析
pretty(context, value)          // 漂亮打印
```

最小工具实现可以短到：

```java
public final class Base32EncodeTool extends AbstractToolPlugin {
    public Base32EncodeTool() {
        super("base32_encode", "Encode UTF-8 text as Base32 (RFC 4648).",
              schema(requiredString("input")));
    }
    @Override
    public String call(JsonNode arguments, ToolContext context) {
        return Base32.encode(requiredText(arguments, "input").getBytes(StandardCharsets.UTF_8));
    }
}
```

### 4.5 `ToolSchemas`——避免手写 JSON Schema

`schema(requiredString("input"), optionalInteger("limit"))` 会生成：

```json
{
  "type": "object",
  "properties": {
    "input": { "type": "string" },
    "limit": { "type": "integer" }
  },
  "required": ["input"],
  "additionalProperties": false
}
```

`additionalProperties: false` 声明客户端应按 schema 构造参数。服务端的运行时校验由各工具的参数读取和业务校验负责。

---

## 5. 注册机制：内置工具 + 外部 SPI 插件

### 5.1 内置工具：工厂方法

`ToolRegistry.withBuiltinTools(objectMapper)` 调 `BuiltinToolPlugins.create(objectMapper)`，后者用一个 `ArrayList` 把所有内置工具实例化并返回：

```java
List<ToolPlugin> plugins = new ArrayList<>();
plugins.add(new JsonFormatTool(jsonToolService));
plugins.add(new JsonCompactTool(jsonToolService));
// ... 按类别注册其余工具
return plugins;
```

工厂方法按类别追加到 `ArrayList`，便于定位和维护同一类工具的注册。

注册时 `ToolRegistry.register()` 做了两件事：

```java
if (plugins.containsKey(spec.name())) {
    throw new IllegalArgumentException("Duplicate tool name: " + spec.name());
}
plugins.put(spec.name(), plugin);
```

即「**重名直接抛异常**」——杜绝两个工具同名互相覆盖。

### 5.2 外部插件：Java SPI

这是本仓库最值得讲的设计。一句话：**外部插件不需要重新编译主程序，把 jar 丢到 `plugins/` 就生效**。

实现路径：

1. **第三方编译一个 jar**，里面有若干 `ToolPlugin` 实现类。
2. jar 里放一份元数据：`META-INF/services/com.example.tools.spi.ToolPlugin`，每行写一个实现类的完全限定名。
3. 启动时 `ToolRegistry.loadExternalPlugins(dir)` 扫 `dir` 下所有 jar，用 `URLClassLoader` 加载，再用 `ServiceLoader.load(ToolPlugin.class, classLoader)` 拿到所有实现实例并注册进来。

核心代码：

```java
URLClassLoader classLoader = new URLClassLoader(
        urls.toArray(URL[]::new),
        ToolPlugin.class.getClassLoader());   // 关键：父类加载器是 ToolPlugin 所在的
ServiceLoader<ToolPlugin> loader = ServiceLoader.load(ToolPlugin.class, classLoader);
for (ToolPlugin plugin : loader) {
    register(plugin);
    loaded++;
}
externalClassLoaders.add(classLoader);
```

### 5.3 Java SPI 原理（通用知识）

SPI = **Service Provider Interface**，从 JDK 6 开始就在标准库里：

- **服务接口**：你定义的接口或抽象类，本仓库是 `com.example.tools.spi.ToolPlugin`。
- **服务实现**：第三方写的实现类。
- **服务声明文件**：jar 里 `META-INF/services/<接口全限定名>`，按行列出实现类全限定名。
- **查找入口**：`ServiceLoader.load(接口.class, classLoader)`，它会：
  1. 在指定 `classLoader` 的资源里枚举所有 `META-INF/services/<接口名>` 文件；
  2. 把每个文件按行解析；
  3. 反射调用每个实现类的**无参构造器**实例化；
  4. 返回懒迭代器。

**没有 Spring，没有注解扫描，纯 JDK 能力。** 优点：零依赖、启动快、易理解；缺点：实现类必须有无参构造（本仓库就是这样要求的）。

### 5.4 为什么要为每个外部插件目录开独立 `URLClassLoader`？

```java
URLClassLoader classLoader = new URLClassLoader(urls, ToolPlugin.class.getClassLoader());
```

- **隔离**：不同 jar 互不污染 classpath，多版本 Jackson 之类的冲突可控。
- **可关闭**：`AutoCloseable`，进程退出/热卸载时能释放 native 资源（本仓库 `ToolRegistry.close()` 会逐一 `classLoader.close()`）。
- **父加载器明确**：把 `ToolPlugin.class.getClassLoader()` 作父加载器，保证插件看到的 `ToolPlugin` 类型和主程序看到的是同一个 Class 实例（不然 `register((ToolPlugin) instance)` 会抛 `ClassCastException`）。

### 5.5 插件目录解析顺序

`ToolRegistry.defaultPluginDirectories()` 按下面优先级合并并去重：

1. 环境变量 `TOOLS_MCP_PLUGINS`（多个用 `:` / `;` 分隔）。
2. 工作目录下 `./plugins`。
3. `./backend/plugins`（开发期常用）。
4. jar 所在目录下 `plugins`。
5. jar 同级父目录下 `plugins`。

也就是说，**部署时把 jar 和 `plugins/` 放一起**就行；开发期直接放 `backend/plugins/` 也能识别。

---

## 6. 用 `hash_digest` 走一遍请求生命周期

假设客户端发：

```json
{"jsonrpc":"2.0","id":42,"method":"tools/call",
 "params":{"name":"hash_digest","arguments":{"input":"abc","algorithm":"SHA-256"}}}
```

走的路径：

1. **I/O 层**：`ToolsMcpServer.run()` 读到这一行字符串。
2. **解析**：`objectMapper.readTree(line)` → `JsonNode`，提取 `id=42`、`method="tools/call"`、`params`。
3. **路由**：`switch(method)` 命中 `tools/call` → `toolsCallResult(params)`。
4. **查表**：`toolRegistry.call("hash_digest", arguments, toolContext)`
   1. `plugins.get("hash_digest")` → `HashDigestTool` 实例（由 `BuiltinToolPlugins.create()` 构造）。
   2. 调 `plugin.call(arguments, context)`。
5. **执行工具**：
   - `requiredText(args, "input")` → `"abc"`
   - `optionalText(args, "algorithm", "SHA-256")` → `"SHA-256"`
   - `MessageDigest.getInstance("SHA-256").digest(...)` 计算 UTF-8 输入的摘要。
   - 工具返回小写十六进制字符串。
6. **包成 MCP 响应**：
   ```json
   {"jsonrpc":"2.0","id":42,"result":{
     "content":[{"type":"text","text":"ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"}],
     "isError":false}}
   ```
7. **写回 stdout** → `out.flush()`。

本仓库的主循环逐行同步处理请求，写完本次响应后再读取下一行。

---

## 7. 怎么自己加一个新工具

最小路径，三步：

### 步骤 1：写一个类继承 `AbstractToolPlugin`

放到合适的子包，比如 `com.example.tools.mcp.builtin.text`：

```java
package com.example.tools.mcp.builtin.text;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;

public final class ReverseStringTool extends AbstractToolPlugin {
    public ReverseStringTool() {
        super("reverse_string",
              "Reverse the input UTF-8 string by code points.",
              schema(requiredString("input")));
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = requiredText(arguments, "input");
        return new StringBuilder(input).reverse().toString();
    }
}
```

### 步骤 2：注册

在 `BuiltinToolPlugins.create()` 的合适分类里 `plugins.add(new ReverseStringTool());`。

### 步骤 3：加单元测试

参考 `backend/src/test/java/com/example/tools/mcp/builtin/text/TextToolsTest.java` 的模式：构造一个 `ToolContext`、把参数包装成 `ObjectNode`、调用 `tool.call(args, ctx)`、断言返回值。

### 想做成「外部插件」而不是「内置」？

1. 新建 maven 子模块，**只**依赖 `com.example.tools.spi` 包（不要依赖 mcp 主程序）。
2. 加 `src/main/resources/META-INF/services/com.example.tools.spi.ToolPlugin` 文件，每行一个实现类全限定名。
3. `mvn package` 出 jar，丢进 `backend/plugins/`，重启 server。

---

## 8. 常见坑与建议

1. **stdout 不能写日志**——任何 `System.out.println` 都会污染 JSON 流。日志统一写 `System.err`。
2. **headless 模式**：用到 AWT / 二维码生成等组件时必须 `java.awt.headless=true`，否则在无显示器容器里崩。
3. **参数 schema 越严越好**：`additionalProperties:false` + 明确 `required` 列表，让模型不会乱传参。
4. **工具返回字符串**：哪怕是结构化数据，也建议返回 JSON 字符串而不是直接抛对象——MCP `content[].text` 字段是字符串，客户端拿到后再二次解析，更兼容。
5. **重名即失败**：注册阶段就抛异常优于运行时被另一个工具悄悄覆盖。
6. **外部插件依赖隔离**：默认 `URLClassLoader` 父加载器是 `ToolPlugin.class` 所在的，意味着插件**能**用到主程序的所有依赖（Jackson、JDK 等）。如果某个插件想带不同版本的依赖，需要在自己 jar 里做 shade，否则会取到主程序版本。

---

## 9. 延伸阅读

- MCP 规范（最新）：<https://modelcontextprotocol.io/specification>
- MCP 介绍博客：<https://www.anthropic.com/news/model-context-protocol>
- JSON-RPC 2.0 规范：<https://www.jsonrpc.org/specification>
- Java `ServiceLoader` 官方文档：<https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/ServiceLoader.html>
- JSON Schema 入门：<https://json-schema.org/learn/getting-started-step-by-step>

---

## 附：本仓库源码快速索引

- `ToolsMcpServer.java`：JSON-RPC main 循环与方法路由
- `ToolRegistry.java`：注册表 + `ServiceLoader` 外部插件加载
- `BuiltinToolPlugins.java`：内置工具的构造工厂
- `spi/ToolPlugin.java`：插件接口（外部 jar 唯一需要实现的契约）
- `spi/ToolSpec.java` / `ToolContext.java` / `AbstractToolPlugin.java` / `ToolSchemas.java`：工具开发支撑层
- `mcp/builtin/<分类>/`：按域分包的具体工具实现

读完这一份再回去翻代码，应该能顺畅地把每个文件「放回它在协议链路里的位置」。
