# Agent 工作手册

| 项 | 值 |
|---|---|
| 版本 | v0.8（草案） |
| 状态 | 待评审 |
| 效力 | 在本仓库动手时的操作约定：构建、验证、契约快照、自检与常见坑；与 [01 技术栈与规范基线](01-技术栈与规范基线.md)、[09 测试与质量门禁](09-测试与质量门禁.md) 冲突时以那两册为准 |
| 上游 | [01 技术栈与规范基线](01-技术栈与规范基线.md)、[09 测试与质量门禁](09-测试与质量门禁.md)、[需求设计总纲](需求设计总纲.md) |

---

## 1. 动手前的三条

1. 先读根目录 `AGENTS.md`、`vane-server/AGENTS.md` 或 `vane-web/AGENTS.md`（按改动范围），再读本文。
2. 任何决策性改动先看 `docs/10-ADR/`；已接受 ADR 的结论不可修改，变更另立 ADR。
3. 起手先跑一次只读自检 `scripts/agent-check.ps1`，确认环境可用、契约未漂移。

## 2. 环境准备

```powershell
$env:JAVA_HOME = 'C:\Users\byqy\.jdks\temurin-25.0.3'   # JDK 25，缺省会误用 JDK 21
cd D:\ProgramData\Code\byqy\tby
```

本地依赖：PostgreSQL 18（`vane-pg`）、Valkey（`vane-valkey`），均为容器；`DB_URL` / `DB_USERNAME` / `DB_PASSWORD` 默认 `jdbc:postgresql://localhost:5432/vane`、`postgres`。

服务账号与凭据：

- 服务账号 `agent-ops`：服务角色、23 个权限、**无删除权限**；凭据在 `C:\Users\byqy\.dsh\vane-agent-credentials.json`，也是 `scripts\agent-check.ps1` 的 `-CredentialsFile` 默认值。
- 代理 Skill 在 OpenViking：`viking://user/default/skills/vane-operator`。

## 3. 常用命令

| 目的 | 命令 |
|---|---|
| 后端测试 | `cd vane-server; .\mvnw.cmd -B test` |
| 覆盖率门禁（行 ≥ 70%） | `cd vane-server; powershell -File .\scripts\verify-coverage.ps1`（脚本在 `vane-server/scripts`，读 `vane-bootstrap\target\site\jacoco-aggregate`） |
| 前端三门禁 | `cd vane-web; pnpm -r typecheck; pnpm -r test; pnpm -r build` |
| 契约一致性 | `powershell -File .\scripts\verify-contracts.ps1 -BaseUrl http://127.0.0.1:8080 -Token <token>` |
| 重新生成契约快照 | `powershell -File .\scripts\update-contracts.ps1 -BaseUrl ... -Token ...` |
| 文档索引一致性 | `pwsh -File .\scripts\gen-doc-catalog.ps1 -Check` |
| 代理只读自检 | `powershell -File .\scripts\agent-check.ps1 -BaseUrl ... -CredentialsFile ...` |
| CLI 自检 | `node tools\vane-cli\vane.mjs check` |
| MCP 冒烟 | `node tools\vane-mcp\smoke.mjs` |

**单模块测试**要带 `-am`，否则会因为兄弟模块未安装而失败：

```powershell
.\mvnw.cmd -B -pl vane-iam -am test
```

## 4. 改了接口要做什么

1. 改 Controller / DTO；
2. 重新生成两份快照：`scripts\update-contracts.ps1`（产出 `openapi/vane.json`、`openapi/capabilities.json`）；
3. 同步 `docs/03` 中受影响的分页 / 错误 / 端点说明；
4. 跑 `.\mvnw.cmd -B test`，确认 `openApiContractMatchesRepositorySnapshot` 与 `capabilityManifestMatchesRepositorySnapshot` 通过。

能力清单**不要手写**：它由 `CapabilityManifestBuilder` 从 Spring 映射、`PermissionCatalog`、`@PreAuthorize` 与 `ErrorCodeRegistry` 运行时生成。

## 5. 错误与幂等

- 新增错误码：`CommonErrors` 加枚举 → 21 个 `i18n/messages*.properties` 补文案 → 声明 `ErrorAction`。`ErrorActionContractTest` 会拦截漏填。
- 幂等键由 `IdempotencyFilter` + `IdempotencyInterceptor` 统一处理，**新增创建类接口不用改幂等代码**；要调整适用范围就改 `IdempotencySupport.isEligible` 并同步 `docs/03` §8。
- 服务账号执行高危写操作需二次确认（`POST /api/v1/agent/confirmations` → `X-Vane-Confirm`）。判定表在 `HighRiskOperations`，拦截器与能力清单的 `requiresConfirmation` 同源：新增一条规则要同时改该类、`docs/03` §11.4 表格与 `HighRiskOperationsTest`，否则口径会漂。演练用 `X-Vane-Dry-Run: true`（数据库回滚，外部副作用不回滚）。

## 6. 常见坑

| 现象 | 原因与处置 |
|---|---|
| `.\mvnw.cmd package` 报无法重命名 jar | 有 java 进程占用 jar。按命令行匹配后停止：`Get-CimInstance Win32_Process -Filter "Name='java.exe'" \| ? { $_.CommandLine -match 'vane-bootstrap.*\.jar' } \| % { Stop-Process -Id $_.ProcessId -Force }`。**不要** `Get-Process java \| Stop-Process`，会误杀 IDE |
| `.ps1` 里有中文就乱码 / 解析报错 | 必须存成 UTF-8 **带 BOM**；编辑工具常把 BOM 去掉 |
| PowerShell 5.1 读 UTF-8 文档中文变乱码 | `Get-Content` 默认按 ANSI；用 `[System.IO.File]::ReadAllLines($p, [Text.Encoding]::UTF8)` |
| 生成类脚本在不同机器产出不同 JSON | `ConvertTo-Json` 在 PS 5.1 与 7 下格式不同；生成文件用手写确定性序列化（见 `scripts/gen-doc-catalog.ps1`） |
| 5.1 报 `SkipHttpErrorCheck` 不存在 | 该参数是 PS 7 才有；从 `$_.ErrorDetails.Message` 或 `$_.Exception.Response` 取错误体 |
| HTTP 请求拿到 HTML 400 | URI 里出现未编码的 `[` `]`（分页参数）；服务端已放开查询字符集，仍建议编码为 `%5B` `%5D` |
| 列表测试「通过」但没校验到东西 | 断言要同时确认状态码 200，否则 400 的 HTML 体也会满足 `doesNotContain` |
| `git push` 报 22 端口超时 | `~/.ssh/config` 已配 `github.com → ssh.github.com:443`；若恢复原通道删掉该段 |
| 前端改了 `packages/shared` 后页面显示原始 key | workspace 包在应用 root 之外，重启对应 dev server |
| 本机请求 `127.0.0.1:8080` 返回 `502 upstream connect failed` | 会话里带着 `HTTP_PROXY`/`HTTPS_PROXY`（`WORKBUDDY_PROXY_SOURCE=system`），本机流量也被代理。清空 `HTTP_PROXY`/`HTTPS_PROXY`、设 `NO_PROXY=127.0.0.1,localhost`，或 `Invoke-RestMethod -Proxy $null` / `curl --noproxy '*'` |
| 命令行起 jar 后监听随机端口 | 环境里已有 `SERVER__PORT`（Spring 宽松绑定到 `server.port`）。显式追加 `--server.port=8080`（命令行参数优先级最高） |
| 命令行起 jar 报 `password authentication failed for user "vane"` | `application.yaml` 默认 `vane/vane`，本地容器是 `postgres/postgres`。起进程时传 `DB_USERNAME=postgres DB_PASSWORD=postgres` |
| `pnpm e2e` 卡在 `Timed out waiting 120000ms from config.webServer` | 同样是本机代理污染：Playwright 探测 `webServer.url` 会把 `127.0.0.1` 也交给 `HTTP_PROXY`，`reuseExistingServer` 判定失败后尝试用 `--strictPort` 再起一个 vite 而端口已占用。跑之前清空 `HTTP_PROXY`/`HTTPS_PROXY`/`http_proxy`/`https_proxy`/`ALL_PROXY` 并设 `NO_PROXY=127.0.0.1,localhost`；清干净后探测 1 秒内完成 |
| `pnpm e2e` 报「E2E 账号 admin 用引导密码和目标密码均无法登录」 | `e2e/global-setup.ts` 默认用全新库的引导密码 `E2e@12345`（或改密后的 `E2eAfter@12345`）。本地开发库的 `admin` 早已改过密，需换全新库 / CI，或显式设 `E2E_ADMIN_INITIAL_PASSWORD` / `E2E_ADMIN_PASSWORD`；注意 `permissions.spec` 还要求账号有 `system:user` 菜单，用受限服务账号跑会失败 |
| 重启浏览器/后端后每次都要重新输密码 | 漏了 `AUTH_COOKIE_SECURE=false`：`application.yaml` 默认 `true`，会下发 `Secure; __Host-REFRESH`，本地 http 地址下浏览器不保存，7 天免登录失效。本地必须设为 `false`（Cookie 降级为 `REFRESH`）；生产恢复 `true`。最稳妥是直接用 `pnpm dev:api`，它已集中这些环境变量 |
| HTML 里读到的中文变成 `副作���` 这类替换符 | 该文件曾被以非 UTF-8 写回。改动这类文件时顺带修掉，并确认写盘为 UTF-8 |

## 7. 角色与分派

- **主代理**：澄清、设计、拆解、评审 diff、跑最终验证、决定不可逆操作。
- **执行代理**：只做分派范围，交付带证据（改了哪、验证命令与真实输出、剩余风险）。
- 并行任务的写域必须互斥；有依赖就排序；汇合时由主代理统一验收。

## 8. 会话交接

临时交接写 `.agent/handover.md`（已 gitignore，不进版本历史）；新会话读完后**删除该文件**，把仍有效的内容并回本文。长期有效的约定才进本文件。

## 9. E2E 冒烟

`cd vane-web && pnpm e2e`（首次先 `pnpm exec playwright install chromium`）。默认连本机 8080 后端、自动拉起 5174 的 admin dev server。完整变量与设计见 `09` §9.2。

本地不想污染开发库时，用隔离实例：Compose 起独立 project（`-p vane-e2e`，`DB_PORT` / `VALKEY_PORT` 换端口）→ 带 `--vane.iam.bootstrap-admin.password=E2e@12345` 在另一个端口起 jar → `E2E_API_URL=... E2E_BASE_URL=... pnpm e2e`。`globalSetup` 会自动完成首登改密并把可用密码写进 `e2e/.runtime.json`。

| 现象 | 原因与处置 |
|---|---|
| `docker compose up` 后 PG 反复重启、日志提示 18+ 数据目录不兼容 | 卷必须挂 `/var/lib/postgresql`，不能挂 `/var/lib/postgresql/data`（已在 `docker-compose.yml` 修正） |
| Compose 的 valkey 容器没有宿主端口映射 | 首次创建时端口被占用会留下无映射的容器，用 `up -d --force-recreate valkey` 重建 |
| E2E 卡在等 health | 后端未启动或 `E2E_API_URL` 指错；`globalSetup` 最多等 120 秒 |
| 用例停在改密页 | `globalSetup` 未完成首登改密；确认引导密码与 `E2E_ADMIN_INITIAL_PASSWORD` 一致，或换全新库重跑 |
| 新增用例找不到 `.el-menu` | Element Plus 会渲染多个子菜单，用 `.el-menu--vertical` 等唯一选择器，别用宽匹配 |

## 10. 模板化交付（M4）

新增业务模块的照抄路径与逐项核对表见 `docs/新增业务模块清单.md`（ADM-15）；需求实现状态见 `02` §6 覆盖矩阵。

**演示数据初始化**（ADM-14）：`scripts/init-demo-data.ps1` 通过既有后台 API 创建演示公告、演示文章与门户会员；内容在 `scripts/demo-data.json`，脚本本体保持 ASCII 以便 PS 5.1 / 7 都能运行。

```powershell
# 只读预览（不写库），凭据来自用户目录，不进仓库
powershell -ExecutionPolicy Bypass -File scripts\init-demo-data.ps1 -Check -Json `
  -CredentialsFile "$env:USERPROFILE\.dsh\vane-agent-credentials.json"

# 实际创建，可重复运行；已存在的条目跳过
powershell -ExecutionPolicy Bypass -File scripts\init-demo-data.ps1 `
  -BaseUrl http://127.0.0.1:8080 -Username admin -Password '<password>'
```

| 现象 | 原因与处置 |
|---|---|
| 中文内容落库变成 `????` | PS 5.1 的 `Invoke-RestMethod` 把字符串体按 ANSI 发送；脚本已改为显式发 UTF-8 bytes，改脚本时不要退回字符串体 |
| `demo-member` 步骤 `skipped` | 登录账号缺 `system:user` 权限，属预期降级；用管理员账号重跑即可 |
| 文章创建失败 | 需要至少一个分类（V19 种子），先确认种子已执行 |
| 想改演示内容 | 只改 `demo-data.json`，不要改脚本；公告标题里的 `[DEMO]` 是幂等标记，去掉后重复运行会重复创建 |
| 生产环境 | **不要运行**；`demo-data.json` 内的会员密码是演示假值，仅限本地/隔离环境 |

新增模块或改了文档头部版本后，跑 `powershell -ExecutionPolicy Bypass -File scripts\gen-doc-catalog.ps1` 重生成 `docs/catalog.json`，再用 `-Check` 校验；CI 会做同一校验。
