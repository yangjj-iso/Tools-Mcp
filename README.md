# Tools MCP Server

一个本地 MCP stdio 服务器，提供常用开发工具能力。项目已移除 Web 前端、Spring REST 接口和登录/多用户能力，当前定位是：本地运行、MCP 客户端调用、插件式扩展。

## 已内置工具

- `json_format`：JSON 格式化
- `json_compact`：JSON 压缩
- `json_validate`：JSON 校验，返回结构化结果
- `json_extract`：按简单路径提取 JSON 字段，例如 `user.name`、`items[0].title`
- `json_mask`：按字段名脱敏 JSON
- `json_diff`：JSON 差异对比
- `base64_encode` / `base64_decode`
- `hex_encode` / `hex_decode`
- `url_encode` / `url_decode`
- `url_parse`：URL 组件和查询参数解析
- `hash_digest`：MD5、SHA-1、SHA-256
- `hmac_digest`：HMAC-SHA1、HMAC-SHA256、HMAC-SHA512
- `jwt_parse`：JWT Header/Payload 解析，不校验签名
- `uuid_generate`：生成 UUID
- `random_string`：生成安全随机字符串
- `timestamp_convert`：时间戳和本地日期时间互转
- `regex_test`：正则匹配测试
- `text_process`：去空行、去重、排序、大小写、统计
- `qr_generate`：生成二维码 PNG Data URL 和 SVG
- `dns_resolve`：本地域名 / IP 解析

## 构建

```bash
cd backend
mvn package
```

生成的可执行 jar：

```text
backend/target/tools-mcp-server-1.0.0.jar
```

## MCP 客户端配置示例

```json
{
  "mcpServers": {
    "tools": {
      "command": "java",
      "args": [
        "-jar",
        "D:\\Code\\work\\tools\\backend\\target\\tools-mcp-server-1.0.0.jar"
      ]
    }
  }
}
```

## 插件机制

每个工具插件实现 `com.example.tools.spi.ToolPlugin`，返回自己的 `ToolSpec`，并在 `call` 方法中处理 MCP `tools/call` 传入的 arguments。

最小插件示例：

```java
package demo;

import com.example.tools.spi.ToolContext;
import com.example.tools.spi.ToolPlugin;
import com.example.tools.spi.ToolSpec;
import com.fasterxml.jackson.databind.JsonNode;

import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

public class EchoPlugin implements ToolPlugin {
    @Override
    public ToolSpec spec() {
        return new ToolSpec("echo", "Return input text.", schema(requiredString("input")));
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        return arguments.path("input").asText();
    }
}
```

插件 jar 必须包含 Java SPI 声明文件：

```text
META-INF/services/com.example.tools.spi.ToolPlugin
```

文件内容是一行一个插件实现类全名：

```text
demo.EchoPlugin
```

## 插件目录

服务器启动时会扫描以下位置中的 `*.jar`：

- 环境变量 `TOOLS_MCP_PLUGINS` 指定的目录，多个目录用系统路径分隔符分开
- 当前工作目录下的 `plugins`
- 当前工作目录下的 `backend/plugins`
- 服务器 jar 所在目录下的 `plugins`
- 服务器 jar 上一级目录下的 `plugins`

推荐开发期直接放到：

```text
backend/plugins
```

插件工具名不能和内置工具或其他插件重复。重复时该插件目录加载失败，内置工具仍可正常启动。

## 本地验证

```bash
cd backend
mvn test
mvn package
```

可以用 JSON-RPC 测试：

```powershell
@'
{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"smoke","version":"0"}}}
{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}
{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"base64_encode","arguments":{"input":"hello"}}}
'@ | java -jar target\tools-mcp-server-1.0.0.jar
```
