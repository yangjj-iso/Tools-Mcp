---
name: testing-tools-mcp
description: End-to-end test the tools-mcp server (stdio JSON-RPC). Use when verifying new or existing built-in tools, regression-testing the registry, or validating that the packaged jar exposes the expected tool set.
---

# Testing the tools-mcp server

This project is a stdio JSON-RPC MCP server (Java 21 / Maven). All testing
is shell-only — there is no GUI, so do NOT start a screen recording. Capture
JSON responses as text evidence instead.

## Quick smoke (always run both)

```bash
cd backend
mvn -q test                       # unit tests (currently 67/67 on the batch-2 branch)
mvn -q -DskipTests package        # produces backend/target/tools-mcp-server-1.0.0.jar
```

## Driving the jar via stdio JSON-RPC

The server reads line-delimited JSON-RPC requests on stdin and writes
responses on stdout. Minimum handshake:

```json
{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"smoke","version":"1.0.0"}}}
{"jsonrpc":"2.0","method":"notifications/initialized"}
{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}
{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"<tool>","arguments":{...}}}
```

For batched smoke tests, write the requests into a JSONL file and pipe:

```bash
cat requests.jsonl | java -jar backend/target/tools-mcp-server-1.0.0.jar > responses.jsonl 2>stderr.log
```

For multi-step flows (e.g. ed25519 keygen → sign → verify) use a Python
driver that spawns the jar with `subprocess.Popen`, reads stdout on a
thread, and writes one request at a time. There is a known-good template
at `/tmp/e2e-batch2.py` from the batch-2 testing session (Devin session
history). Adapt rather than rewrite from scratch.

## CRITICAL: the schema is the source of truth

Before asserting against any tool, **open its `*.java` source under
`backend/src/main/java/com/example/tools/mcp/builtin/`** and read its
`schema(…)` block. Argument names vary across tools — they are NOT all
`input`.

Examples to remember:

| Tool | Arg name(s) | Notes |
|---|---|---|
| `case_convert`, `slug_make`, `html_escape`, `html_unescape`, `idn_encode`, `idn_decode`, `diff_text`, `sha3_digest`, `envfile_parse` | `input` | Plain text in. |
| `hkdf_derive` | `ikm` + `ikmFormat`, `salt` + `saltFormat`, `info` + `infoFormat`, `hash`, `length` | `*Format` (NOT `*Encoding`). |
| `ed25519_sign` | `message`, `privateKeyPem` | Returns bare base64 string. |
| `ed25519_verify` | `message`, `signatureBase64`, `publicKeyPem` | Returns `{"valid": bool, ...}`. |
| `ed25519_keygen` | (no args) | Returns `{"privateKeyPem", "publicKeyPem"}`. |
| `ipv6_expand` / `ipv6_compress` | `address` | |
| `subnet_split` | `cidr`, `newPrefix` or `count` | |
| `otp_*` | `secret` (base32), `counter`/`timestampSeconds`, `digits`, `hash`, `otp` (verify) | |
| `color_convert` | `input` (hex/rgb/hsl/hsv) | Returns `{"rgb", "hsl", "hsv", "hex"}`. |
| `retry_plan` | `attempts`, `baseMs`, `strategy`, `jitter`, `includeImmediate` | `strategy ∈ constant/linear/exponential`, `jitter ∈ none/full/equal/decorrelated`. |

## Return-shape conventions

Each `tools/call` response wraps the tool output in `result.content[0].text`.
That text is **either a JSON object or a bare string** — depends on the tool.
Your driver must try `json.loads(text)` and fall back to the raw string.
Current shape map (verify against source if uncertain):

- JSON object: `hkdf_derive`, `sha3_digest`, `ipv6_*`, `subnet_split`,
  `otp_*`, `semver_*`, `color_convert`, `retry_plan`, `envfile_parse`,
  `ed25519_keygen`, `ed25519_verify`, and most security/network/data
  tools.
- Plain string: `case_convert`, `slug_make`, `html_escape`,
  `html_unescape`, `idn_encode`, `idn_decode`, `diff_text`,
  `ed25519_sign`, and most pure text-transform tools.

## Adversarial vectors for crypto/network

Use externally-defined expected values so a broken implementation fails
loudly:

- SHA3-256("abc") = `3a985da74fe225b2045c172d6bd390bd855f086e3e9d525b46bfe24511431532` (NIST)
- HKDF-SHA256 RFC 5869 Case 1 OKM = `3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865`
- HOTP RFC 4226 secret `12345678901234567890`, counter 0 = `755224`
- TOTP RFC 6238 SHA1, t=59, 8 digits = `94287082`
- IPv6 RFC 5952 `2001:db8::1` round-trips through expand+compress
- SemVer 2.0.0: `1.0.0-alpha < 1.0.0`

## Reporting

Post ONE consolidated PR comment with a results table; collapse non-critical
sections with `<details>`. Include the Devin session URL. Do NOT post
multiple comments per PR.

## Devin Secrets Needed

None. The repo has no auth, no external services, no API keys. All
testing runs against the local jar built from source.
