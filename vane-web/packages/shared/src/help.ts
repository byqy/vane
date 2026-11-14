/**
 * 后台页面内帮助（标题旁的「?」）的页面标识与文案键约定。
 *
 * 每个页面标识对应 `locales/help/<locale>.ts` 里的两条文案：
 * `help.<page>.what`（这个页面用来做什么）与 `help.<page>.steps`（怎么用，按行分条）。
 * 键集合由 `help.test.ts` 强制校验，新增页面必须同时补齐 20 种语言。
 */
export const helpPages = [
  'users',
  'roles',
  'depts',
  'perms',
  'configs',
  'dicts',
  'serials',
  'notices',
  'pages',
  'navs',
  'banners',
  'articles',
  'categories',
  'tags',
  'jobs',
  'files',
  'mail',
  'health',
  'operLogs',
  'loginLogs'
] as const

export type HelpPage = (typeof helpPages)[number]

/** 帮助抽屉的通用文案键（标题、三个小标题、入口按钮的无障碍名称）。 */
export const helpCommonKeys = {
  title: 'help.title',
  what: 'help.what',
  steps: 'help.steps',
  guide: 'help.guide',
  open: 'help.open'
} as const

/** 某个页面的帮助文案键。 */
export function helpKeys(page: HelpPage): Record<'what' | 'steps', string> {
  return { what: `help.${page}.what`, steps: `help.${page}.steps` }
}

/**
 * 可选的第三板块「接入指南」键：只有部分页面提供（如 roles 的 Agent 接入）。
 * 是否存在按当前语言判断（`te(key, locale)`），不做跨语言回退，避免所有页面都显示。
 */
export function helpGuideKey(page: HelpPage): string {
  return `help.${page}.guide`
}

/**
 * 接入指南附带的示例代码块（语言无关：JSON、命令与接口路径不翻译）。
 * 不走 i18n——vue-i18n 会把 `{…}` 解析成插值，JSON 示例必须作为常量渲染。
 */
export const guideExamples: Partial<Record<HelpPage, string>> = {
  roles: [
    '# 方式〇：登录后从部署的后端直接下载工具脚本（零依赖单文件，Node 直接跑）',
    'GET /api/v1/agent/tools/mcp-server  → server.mjs   # MCP server',
    'GET /api/v1/agent/tools/cli         → vane.mjs     # CLI',
    '',
    '# 方式一：MCP 客户端配置（推荐，Agent 自动获得工具）',
    '# VANE_BASE_URL 按实际部署地址修改（本地开发默认 http://127.0.0.1:8080）',
    '{',
    '  "mcpServers": {',
    '    "vane": {',
    '      "command": "node",',
    '      "args": ["<仓库路径>/tools/vane-mcp/server.mjs"],',
    '      "env": {',
    '        "VANE_BASE_URL": "http://127.0.0.1:8080",',
    '        "VANE_USERNAME": "agent-ops",',
    '        "VANE_PASSWORD": "<从凭据文件读取>"',
    '      }',
    '    }',
    '  }',
    '}',
    '',
    '# 方式二：CLI（脚本型 Agent）',
    'node tools/vane-cli/vane.mjs check                  # 开工自检',
    'node tools/vane-cli/vane.mjs capabilities --compact # 查看可用操作',
    'node tools/vane-cli/vane.mjs get  /api/v1/admin/notices --query "page[size]=5"',
    'node tools/vane-cli/vane.mjs post /api/v1/admin/notices --body \'{...}\'  # 自动带幂等键',
    '',
    '# 方式三：裸 HTTP',
    'POST /api/v1/auth/login          {"username":"agent-ops","password":"…"} → accessToken',
    'GET  /api/v1/agent/capabilities  # 能做什么、所需权限码、是否需二次确认',
    'POST /api/v1/agent/confirmations # 高危写操作前申请令牌 → 请求头 X-Vane-Confirm'
  ].join('\n')
}

/** 帮助文案按行分条：去掉行首的项目符号，交给列表渲染。 */
export function helpLines(text: string): string[] {
  return text
    .split('\n')
    .map((line) => line.trim())
    .filter((line) => line.length > 0)
    .map((line) => line.replace(/^[·•\-]\s*/, ''))
}
