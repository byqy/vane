-- 门户账号体系（ADR-031）：注册开关、门户会员角色与部门。
-- 只新增种子数据，不新增表/列；已执行过的脚本保持原样。

-- 注册默认关闭：模板复制到新机构后不应凭空开放公网注册，由部署方在后台「系统参数」显式开启。
INSERT INTO sys_config (config_key, value_json, value_type, description, editable)
VALUES ('portal.register.enabled', 'false'::jsonb, 'BOOL', '门户注册开关（默认关闭，开启后访客可自助注册）', true)
ON CONFLICT (config_key) DO NOTHING;

-- 门户会员：零权限码 + data_scope=SELF。/auth/me 的菜单由权限项生成，因此注册用户无法进入任何后台功能。
INSERT INTO iam_role (id, code, name, data_scope, builtin, sort_no)
SELECT '10000000-0000-4000-8000-000000000005', 'PORTAL_MEMBER', '门户会员', 'SELF', true, 90
WHERE NOT EXISTS (SELECT 1 FROM iam_role WHERE code = 'PORTAL_MEMBER' AND deleted_at IS NULL);

-- iam_user.dept_id 非空，注册用户挂在这个独立部门，避免混入企业组织树。
INSERT INTO iam_dept (id, code, name, sort_no)
SELECT '20000000-0000-4000-8000-000000000001', 'PORTAL', '门户用户', 90
WHERE NOT EXISTS (SELECT 1 FROM iam_dept WHERE code = 'PORTAL' AND deleted_at IS NULL);
