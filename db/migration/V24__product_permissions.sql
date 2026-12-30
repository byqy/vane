-- 拆分产品写/发布/删除细粒度权限（继承已有 content:product 角色授权，幂等）。

INSERT INTO iam_role_permission (role_id, permission_code)
SELECT rp.role_id, p.code
  FROM iam_role_permission rp
 CROSS JOIN (VALUES
     ('content:product:create'),
     ('content:product:update'),
     ('content:product:publish'),
     ('content:product:delete')
 ) AS p(code)
 WHERE rp.permission_code = 'content:product'
ON CONFLICT (role_id, permission_code) DO NOTHING;
