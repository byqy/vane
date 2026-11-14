# 变更记录

本项目遵循 [语义化版本](https://semver.org/lang/zh-CN/)。0.x 阶段接口与表结构可能变动，升级前请阅读对应版本说明。

## [Unreleased]

### 变更

- **业务编号规则模块（ADM-07 / ADR-033）**：补齐 `02` §6 里唯一未实现的后台 P1。新增 `SerialPattern`（前缀 / 日期段 / `{seq:N}` 序列 / Luhn 校验位）与 `SerialNumberService`（事务内 `SELECT ... FOR UPDATE` 行锁防重号、UTC 按日/月/年重置）；新增 `/api/v1/admin/serial-rules` 六个端点（列表、新建、编辑、删除、只读预览、取号），取号可直接由业务模块注入服务调用。删除为硬删除且不提供序列重置，避免重号。
- **权限与契约**：`PermissionCatalog` 新增 1 个菜单 + 4 个按钮权限码（88 → 93），V22 迁移把新码授予两个内置管理员角色（授权行 213 → 223）；新增 3 个错误码与 21 语言文案，OpenAPI 与能力清单快照同步刷新（能力清单 176 → 182 个操作）。删除端点自动落入 ADR-030 高危操作规则。
- **后台编号规则页**：`/system/serial` 列表 / 表单 / 预览 / 取号，带页面帮助与字段帮助；按 M4「新增业务模块清单」逐项核对落地（20 语言界面文案、审计、越权用例、契约快照、文档状态）。中文（简/繁）与英文为真译，**其余 17 种语言暂以英文兜底，待母语审校**。
- **测试**：新增 4 个模板单元测试与 3 个集成用例（CRUD/预览/取号、20 线程并发不重号与周期重置、越权 403），前端新增 3 个组件用例；后端 344 个测试、前端 271 个测试全绿。
- **门户注册选填项与必填标志（ADR-032）**：注册请求只有用户名 / 密码必填，手机号、验证码、邮箱均选填；填写手机号仍须有效短信验证码（缺失返回 `SMS.CODE.INVALID`），未填则跳过短信验证、`iam_user.phone` 存 `NULL`。门户注册页给必填项加红色 `*` 与无障碍标签，给选填项标注「选填」，手机号为空时禁用验证码输入框与「获取验证码」按钮，提交时不再发送空的 `phone` / `code`；20 语言新增 `portal.auth.optional` / `portal.auth.required`。
- **未绑定手机号的账号无法自助找回密码**（找回仍走短信），只能由管理员在后台重置；已写入 ADR-032、`03` §14 与 `02` §6 作为已知限制。注册默认关闭与门户会员零权限角色保持不变。
- **契约与测试**：`openapi/vane.json` 中 `RegisterRequest.required` 由 4 项收敛为 2 项；新增 2 个后端集成用例（无手机号注册成功、填手机号缺验证码被拒）与 2 个前端组件用例（必填标志、留空提交）。
- **M4 模板化交付（ADM-14/15）**：`02` 新增 §6 实现状态与覆盖矩阵，逐条给出 32 条需求的落点与缺口（24 已实现含本轮补齐 2 条、6 部分、2 未实现；13 个 P0 中 12 个已实现），作为 M2 需求基线冻结的核对依据；新增 `docs/新增业务模块清单.md`——以公告模块为参考的文件地图、16 项逐项核对表、易漏注册点与完成定义（ADR-013 明确不提供代码生成器，故不塞入无业务语义的示例实体）；新增 `scripts/init-demo-data.ps1` + `demo-data.json`，通过既有后台 API 幂等创建演示公告/文章/门户会员，支持 `-Check` 只读预览与 `-Json` 报告，凭据外置不入库，中文内容以显式 UTF-8 bytes 发送（PS 5.1 按 ANSI 发送会变成 `????`）。隔离库 `vane_demo` 实跑创建成功、二次运行全部 `exists` 跳过。
- **文档索引同步**：总纲 v0.82 将 M4 标记为「首版已交付」（M2/M3 评审仍待）、README 补模板化交付现状与阅读顺序第 14 项、Agent 手册 v0.7 新增 §10 模板化交付用法与常见坑、`gen-doc-catalog.ps1` 新增 13 号条目并重新生成 `docs/catalog.json`。
- **ADR-031 评审结论落定 + 门户个人中心（PTL-05/06）**：ADR 状态由「提案」改为「已接受」，4 个待决问题明确为注册默认关闭、找回仅短信（邮箱渠道待真实场景触发）、门户会员零权限、个人中心本期实施。
- **个人中心后端**：新增 `GET /api/v1/auth/sessions`（活跃会话族）、`DELETE /api/v1/auth/sessions/{familyId}`（撤销单设备）、`POST /api/v1/auth/account/close`（自助注销：校验密码 → 状态 `DISABLED` + 软删除 → 清空邮箱 / 手机 / 昵称 → 撤销全部 refresh 族）。注销仅门户会员可用，用户名保留但不可再次注册防冒用；能力清单 173 → 176 个操作。
- **门户个人中心页**：`/{locale}/account` 分资料 / 改密 / 语言与时区偏好 / 会话与设备 / 隐私与注销五个板块，页头用户名可直达；会话过期跳转修正为同语言登录页（原 `/login` 会丢失语言与跳转地址）。20 语言 × 25 个文案键，新增 7 个页面测试。
- **消息通知中心本期不做**（仓库无消息模型，避免空壳功能），已写入 ADR-031 评审结论。

- **门户账号体系（ADR-031、PTL-03）**：后端新增 `POST /api/v1/auth/register` 与 `/api/v1/auth/password/reset`，注册默认由系统参数 `portal.register.enabled` 关闭、新用户绑定零权限 `PORTAL_MEMBER` 角色与 `PORTAL` 部门；注册与找回复用短信验证码（新增 `REGISTER` 场景），找回失败统一错误码防账号枚举、成功后撤销全部 refresh 族。新增 5 个错误码（21 语言文案）与 5 个集成测试。
- **门户页面（PTL-02/03）**：新增登录、注册、找回密码与 403 / 404 / 500 / 维护模式错误页，页头按会话显示登录入口与退出，刷新后靠 refresh Cookie 静默恢复；20 语言 × 21 个文案键，新增 5 个前端测试。
- **迁移 V21**：写入注册开关、门户会员角色与部门种子（不新增表/列）。
- **E2E 冒烟接入 CI**：新增 `@playwright/test 1.65.0` 与 `vane-web/e2e/` 六个 Chromium 用例（登录、刷新免密恢复、公告 CRUD、权限可见性、i18n 切换）；`globalSetup` 等后端健康并自动完成首登强制改密，测试凭据全为假值、不读取真实账号。CI 新增 `e2e` job：Compose 起 PG/Valkey → 构建启动 jar → `pnpm e2e`，失败上传报告。两个 Vite dev server 支持 `VITE_API_TARGET` 指向隔离后端。
- **Compose 修复**：PostgreSQL 18 要求卷挂 `/var/lib/postgresql`（原挂 `/var/lib/postgresql/data` 会被判定为旧版数据并拒绝启动）；valkey 增加可选宿主端口映射 `VALKEY_PORT`，供应用不在 Compose 内运行时连接。
- **帮助抽屉重排版**：默认只显示简介卡与编号步骤，较长的「接入指南」与「示例配置」改为两级按需展开，代码块加复制按钮与等宽排版；修复指南文案换行被二次转义导致 6 条要点挤成一大段的问题（20 种语言），并加分条数回归断言。
- **登录页「保持登录」**：`login` / `mfa/verify` 请求体新增 `rememberMe`（缺省 true）；`false` 时下发会话级 Cookie（`REFRESH-SESSION`，无 `Max-Age`），refresh 轮换保持会话级，登出同时清除两种 Cookie。前端新增保持登录勾选、记住上次用户名与切换账号、会话过期提示与正确的 `/admin/login` 跳转；20 种语言文案。修复本地开发漏设 `AUTH_COOKIE_SECURE=false` 导致重启后必须重新输密码的问题，并固化到 `pnpm dev:api` 与 playbook。
- **Agent 工具随 jar 分发**：新增只读端点 `GET /api/v1/agent/tools/mcp-server` 与 `/api/v1/agent/tools/cli`（登录即可，无特殊权限码），从 jar 内分发零依赖的 MCP server 与 CLI 脚本——部署后接 Agent 无需访问代码仓库；打包内容与 `tools/` 源文件由同步测试守护。
- **后台角色页支持服务角色与 Agent 授权说明**：角色新建/编辑表单新增「服务角色」开关（此前只能靠 API 设置 `service`），列表对服务角色打标；页面帮助与字段帮助（20 种语言）说明如何创建服务角色、授予最小权限并让 Agent 通过 `/api/v1/agent/capabilities` 自发现可用操作。
- **依赖基线批量升级**（ADR-028）：Spring Boot 4.1.2、JaCoCo 0.8.15、libphonenumber 9.0.42、Vite 8.3.5、vue-i18n 11.4.16、jsdom 30.1.3、unplugin-vue-components 32.1.0、unplugin-auto-import 21.1.0；CI 动作升级至 actions/checkout@v7、actions/setup-java@v6、actions/setup-node@v7、pnpm/action-setup@v6。
- **任务锁降级**：Valkey 不可用时定时任务跳过本轮并限频告警，不再抛出连接异常堆栈。
- **CI 修复**：Maven wrapper 的分发地址由 `maven.aliyun.com` 改为中央仓库 `repo.maven.apache.org`，解决 GitHub Actions 后端 job 因镜像在境外不可达而持续失败的问题。
- **默认语言修复**：服务端默认语言固定为 `zh-CN`（`spring.web.locale`），不再随宿主机 locale 变化；新增默认语言回归测试，集成测试 46 → 47。
- **依赖分组**：Dependabot 的补丁与次版本升级合并为单个 PR，主版本升级仍单独提 PR。
- **前端测试工具链升级**（ADR-029）：Vitest 3.2.7 → 5.0.5、`@types/node` 24.19.2 → 26.6.5；248 个前端测试、typecheck 与构建全部通过。
- **Agent 可操作性契约**（ADR-030，P0-1）：引入 `springdoc-openapi 3.1.1`，输出 OpenAPI 3.1.0 契约（`/v3/api-docs`，需认证），仓库快照 `openapi/vane.json`，并由集成测试逐字节比对拦截契约漂移；新增 `scripts/verify-openapi.ps1` 与 `scripts/update-openapi.ps1`。集成测试 47 → 48。
- **错误恢复指令**（ADR-030，P0-2）：错误体新增 `action`（五档恢复指令）与 `retryable`，字段级错误另带 `field`（JSON Pointer）；82 个错误码逐个声明 `ErrorAction`，前端按未知成员忽略处理，既有 `code` 与状态码映射不变。
- **能力清单**（ADR-030，P0-3）：新增 `GET /api/v1/agent/capabilities`（需认证），由运行时元数据生成 167 个操作（方法、路径、权限码、副作用、幂等性、OpenAPI 锚点）与 82 条错误码目录；快照 `openapi/capabilities.json` 由集成测试锁定。契约脚本合并为 `scripts/verify-contracts.ps1` 与 `scripts/update-contracts.ps1`。
- **幂等执行**（ADR-030，P0-4）：支持 `Idempotency-Key` 请求头——同键同体重放首次响应（带 `Idempotent-Replayed: true`），同键异体或处理中返回 `409 REQUEST.IDEMPOTENCY_CONFLICT`（处理中带 `Retry-After`）；键存 Valkey，窗口 24 小时（`vane.idempotency.ttl`）。
- **Agent 自检脚本**（ADR-030，P0-5）：新增 `scripts/agent-check.ps1`——一条命令只读体检健康、登录、能力清单、两份契约快照、错误恢复指令、权限边界与幂等协议，输出 JSON 报告。
- **文档目录**（ADR-030，P1）：新增 `docs/catalog.json`（id / 权威主题 / 适用任务 / 版本 / 依赖 / 锚点 六字段），由 `scripts/gen-doc-catalog.ps1` 从文档头部生成，CI 增加一致性校验；同时修复后台列表泄漏软删除记录（公告 / 内容页 / 文章 / 角色 / 部门）。
- **审计事件投影**（ADR-030，P1）：新增 `GET /api/v1/agent/events`（需 `audit:oper-log`），按 `since`/`until` 时间窗与游标分页读取审计事件，仅暴露排障字段；游标保留微秒精度，避免同一条记录在下一页重复。
- **批量端点**（ADR-030，P1）：新增 `POST /api/v1/agent/batch`——最多 20 个写操作一次提交，逐项返回 `{ id, status, body, action, replayed }`，全部成功 `200`、存在失败 `207`；通过本机回环转发复用既有校验、权限、审计与幂等。
- **服务角色**（ADR-030，P1）：`iam_role` 新增 `service` 列（迁移 V20），角色创建/修改支持标记服务角色，列表返回该标志；权限码仍取自 `PermissionCatalog` 既有码，不新增通配权限。
- **游标分页统一**（ADR-030，P1）：审计日志、文章后台列表、审计事件投影统一支持 `page[after]` + `page.after/hasNext`（共享 `CursorToken`，保留微秒精度）；另外放开 Tomcat 查询字符集，未编码的 `page[size]` 不再返回 HTML 400。
- **CLI 与 MCP server**（ADR-030，P2）：新增 `tools/vane-cli`（命令行：能力清单、审计事件、任意请求、批量、自检）与 `tools/vane-mcp`（stdio MCP server，工具由能力清单动态生成、按账号权限过滤），均零依赖；`tools/README.md` 为使用说明。
- **高危操作二次确认**（ADR-030，P2）：服务账号执行 `DELETE` 前须先 `POST /api/v1/agent/confirmations` 取令牌（5 分钟、一次性、绑定操作者/方法/路径），再以 `X-Vane-Confirm` 回传，缺失返回 `428 REQUEST.CONFIRMATION.REQUIRED`；人工账号与后台界面不受影响。
- **演练模式**（ADR-030，P2）：请求头 `X-Vane-Dry-Run: true` 时整请求在恒回滚事务中执行，校验/权限/审计照跑、响应照回但数据库不落库；外部副作用（短信/邮件/文件）不回滚，已在文档中标注。
- **二次确认范围扩展**（ADR-030，P2）：判定收敛为一张「方法 + 路径」规则表（`HighRiskOperations`），拦截器与能力清单同源；除 `DELETE` 外新增角色授权、角色数据范围变更、账号角色分配、密码重置、关闭 MFA 五类高危写操作。能力清单每个操作新增 `requiresConfirmation` 字段（170 个操作中 22 个需确认），非高危写操作申请令牌返回 `400`。

## [0.1.0] - 2026-10-27

首个公开版本（0.x 草案）。

### 包含内容

- **后端**：Spring Boot 4 / Java 25 多模块工程（9 个模块），认证与刷新令牌轮换、MFA（TOTP）、RBAC + 五级数据范围、用户/角色/权限点/组织、系统参数与字典、审计（操作日志 + 登录日志 + 字段级变更）、文件存储、内容体系（公告 / 内容页 / 导航 / 轮播 / 文章 / 分类 / 标签 / 搜索）、官网产品（多语言 + 媒体集 + 视频）、定时任务、邮件服务（SMTP + 异步队列）、短信服务（服务商、模板绑定、群发、回执与上行）。
- **前端**：pnpm workspace（`packages/shared` + `apps/admin` + `apps/portal`）；管理端 18 个菜单、页面内帮助与字段级帮助；门户为企业官网形态（首页 / 公司介绍 / 产品中心 / 产品详情 / 联系我们 / 新闻）。
- **国际化**：20 种语言，界面文案入仓库、运营内容入数据库。
- **数据模型**：50 张表，Flyway V1–V19 单一建库来源，含示例官网内容种子。
- **文档**：11 份设计分册 + 25 篇 ADR + 术语表。

### 质量基线

- 后端 274 个测试（228 单元 + 46 集成），行覆盖率 84.3%。
- 前端 248 个测试（shared 40 + portal 53 + admin 155），typecheck 与 build 通过。

### 已知限制

- 0.x 草案：接口、表结构、内部模块可能调整，不保证向后兼容。
- Playwright E2E 未接入；示例官网内容不含图片/视频素材（需在后台上传）。
- 视频以原文件播放，未做转码与 CDN；文件存储默认本地磁盘（S3 抽象预留未实现）。
