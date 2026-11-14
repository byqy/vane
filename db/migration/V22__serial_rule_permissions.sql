-- V22: 编号规则权限（ADM-07 / ADR-033）。
-- ADR-021 之后权限点定义只存在于 PermissionCatalog，数据库仅保留「角色 → 权限码」的授权关系；
-- 新增权限码必须显式授予内置管理员角色，否则超级管理员也会看不到新菜单。
-- 运营 / 审计员 / 门户会员不授予：编号规则属于系统配置，不属于内容与审计职责。

INSERT INTO iam_role_permission (role_id, permission_code) VALUES
('10000000-0000-4000-8000-000000000001', 'system:serial'),
('10000000-0000-4000-8000-000000000001', 'system:serial:create'),
('10000000-0000-4000-8000-000000000001', 'system:serial:update'),
('10000000-0000-4000-8000-000000000001', 'system:serial:delete'),
('10000000-0000-4000-8000-000000000001', 'system:serial:generate'),
('10000000-0000-4000-8000-000000000002', 'system:serial'),
('10000000-0000-4000-8000-000000000002', 'system:serial:create'),
('10000000-0000-4000-8000-000000000002', 'system:serial:update'),
('10000000-0000-4000-8000-000000000002', 'system:serial:delete'),
('10000000-0000-4000-8000-000000000002', 'system:serial:generate')
ON CONFLICT (role_id, permission_code) DO NOTHING;
