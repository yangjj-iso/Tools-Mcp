# Tools MCP Server

一个本地 MCP stdio 服务器，提供常用开发工具能力。项目已移除 Web 前端、Spring REST 接口和登录/多用户能力，当前定位是：本地运行、MCP 客户端调用、插件式扩展。

## 已内置工具

### 开发工具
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

### 网络运维
- `tcp_port_check`：探测单个 TCP 端口是否可达，可读取 banner
- `tcp_port_scan`：批量 TCP 端口扫描，单次最大 1024 个端口，最大并发 64
- `http_request`：发起 HTTP/HTTPS 请求，返回状态码、响应头、响应体（最大 1 MiB）
- `tls_inspect`：建立 TLS 连接并返回协议、加密套件与证书链
- `dns_lookup`：JNDI 扩展 DNS 解析（A/AAAA/MX/TXT/CNAME/NS/PTR/SRV/SOA/CAA）
- `whois_lookup`：直连 WHOIS 服务器（默认 `whois.iana.org`）
- `ip_info`：将 IP 按 RFC 范围分类（RFC1918 私网、CGNAT、链路本地等）并反向解析
- `cidr_calc`：计算 CIDR 网络/广播/掩码/可用主机数，并测试地址归属
- `ping_host`：通过 `InetAddress.isReachable` 多次探测主机
- `url_safety_check`：URL 钓鱼/恶意启发式打分（IP 主机、punycode、嵌入凭证、可疑 TLD 等）
- `ipv6_expand` / `ipv6_compress`：IPv6 地址展开与 RFC 5952 短格式压缩
- `subnet_split`：将 CIDR 等分为更小子网（IPv4 / IPv6，可按 newPrefix 或 count）

### 安全检测
- `password_strength`：密码强度评分、熵估算与常见模式识别
- `password_generate`：按策略生成强密码（多字符类、可去歧义字符）
- `secret_scan`：扫描 AWS / GitHub / Slack / Google / Stripe / 私钥 / JWT / 通用凭证泄露
- `entropy_calc`：计算输入的 Shannon 熵（按字符或字节）
- `pem_decode`：识别并解码 PEM 区块（证书 / 私钥 / 公钥）
- `cert_parse`：解析 X.509 证书（PEM 或 base64 DER），返回 subject/issuer/SAN/指纹
- `jwt_verify_hs`：用共享密钥校验 HS256/HS384/HS512 签名的 JWT
- `command_safety_check`：识别危险 Shell 命令（`rm -rf /`、fork bomb、`curl|sh` 等）
- `sql_injection_check`：启发式扫描 SQL 注入特征（tautology、UNION SELECT、SLEEP、`xp_cmdshell` 等）
- `otp_totp_generate` / `otp_totp_verify`：RFC 6238 TOTP 生成与窗口验证（默认 SHA1、30s、6 位）
- `otp_hotp_generate`：RFC 4226 HOTP 计数器型一次性密码

### 加密原语
- `aes_gcm_encrypt` / `aes_gcm_decrypt`：AES-256-GCM 对称加解密，支持 AAD
- `rsa_keygen`：生成 2048/3072/4096 位 RSA 密钥对，PEM 输出
- `rsa_sign` / `rsa_verify`：使用 PKCS#8 / SPKI PEM 进行 RSA 签名 / 验签
- `ed25519_keygen` / `ed25519_sign` / `ed25519_verify`：Ed25519 密钥对生成、签名与验签
- `pbkdf2_hash` / `pbkdf2_verify`：PBKDF2-HMAC-SHA1/256/512 派生密钥与验证（`$alg$iters$salt$hash` 编码）
- `hkdf_derive`：HKDF（RFC 5869）派生密钥，支持 SHA-1/256/384/512
- `sha3_digest`：SHA3-224/256/384/512 摘要

### 编码取证
- `base32_encode` / `base32_decode`：RFC 4648 Base32
- `unicode_escape` / `unicode_unescape`：`\uXXXX` 互转
- `rot13`：ASCII 字母 ROT13
- `caesar_cipher`：可配置位移的凯撒密码
- `morse_encode` / `morse_decode`：国际摩尔斯电码互转

### 运维分析
- `cron_parse`：解析 5 段 cron 表达式，给出下 N 次执行时间（支持时区）
- `log_summarize`：汇总日志（NCSA combined / 日志级别），Top IP / Path / Status / UA
- `user_agent_parse`：启发式解析浏览器、操作系统、设备族、Bot 标记
- `envfile_parse`：解析 dotenv 格式（支持注释、引号、变量展开）
- `retry_plan`：生成重试退避时间表（constant/linear/exponential、可选 jitter）

### 数据格式
- `csv_to_json` / `json_to_csv`：CSV ⇄ JSON 数组互转，支持自定义分隔符
- `xml_format`：XML 美化输出，可配置缩进

### 文本与开发
- `semver_check`：解析 SemVer 2.0.0 字符串，返回 major/minor/patch/prerelease/build
- `semver_compare`：按 SemVer 规范比较两个版本，返回 -1 / 0 / 1
- `case_convert`：camel / pascal / snake / kebab / screaming_snake / train / dot / title 等命名风格互转
- `slug_make`：从任意文本生成 URL slug（NFKD 折叠重音、可定制分隔符）
- `html_escape` / `html_unescape`：HTML 实体转义与还原（含命名实体与数字实体）
- `idn_encode` / `idn_decode`：国际化域名 Punycode（xn--…）互转
- `color_convert`：颜色格式互转（hex / rgb / rgba / hsl / hsla / hsv）
- `diff_text`：生成两段文本的 unified diff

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
