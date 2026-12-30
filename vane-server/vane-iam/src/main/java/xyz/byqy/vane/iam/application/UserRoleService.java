package xyz.byqy.vane.iam.application;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;
import xyz.byqy.vane.iam.domain.IamRoleRepository;
import xyz.byqy.vane.iam.domain.IamUser;
import xyz.byqy.vane.iam.domain.IamUserRepository;

/** 用户-角色分配（ADM-01）：整体替换，空列表即清空；受数据范围与不越权授权约束。 */
@Service
public class UserRoleService {

    private static final String SUPER_ADMIN = "SUPER_ADMIN";

    private final JdbcTemplate jdbc;
    private final IamUserRepository users;
    private final IamRoleRepository roles;
    private final RoleAssignmentRepository assignments;
    private final DataScopeResolver scopeResolver;

    public UserRoleService(JdbcTemplate jdbc, IamUserRepository users, IamRoleRepository roles,
                           RoleAssignmentRepository assignments, DataScopeResolver scopeResolver) {
        this.jdbc = jdbc;
        this.users = users;
        this.roles = roles;
        this.assignments = assignments;
        this.scopeResolver = scopeResolver;
    }

    @Transactional(readOnly = true)
    public List<UUID> roleIdsOf(UUID actorId, UUID actorDeptId, UUID userId) {
        requireUserInScope(actorId, actorDeptId, userId);
        return jdbc.query("select role_id from iam_user_role where user_id = ? order by role_id",
                (rs, rowNum) -> rs.getObject("role_id", UUID.class), userId);
    }

    @Transactional
    public void replaceRoles(UUID actorId, UUID actorDeptId, UUID userId, List<UUID> roleIds) {
        requireUserInScope(actorId, actorDeptId, userId);
        boolean actorSuperAdmin = actorId != null && roles.findRoleCodesByUserId(actorId).contains(SUPER_ADMIN);
        if (!actorSuperAdmin && actorId != null && actorId.equals(userId)) {
            throw new ApiException(CommonErrors.AUTH_FORBIDDEN);
        }
        Set<String> actorPermissions = actorSuperAdmin || actorId == null
                ? Set.of()
                : Set.copyOf(assignments.permissionCodesOfUser(actorId));
        boolean actorHasAllScope = actorSuperAdmin || (actorId != null
                && roles.findDataScopesByUserId(actorId).contains("ALL"));

        List<UUID> targetRoleIds = roleIds == null ? List.of() : roleIds.stream().distinct().toList();
        for (UUID roleId : targetRoleIds) {
            List<Map<String, Object>> found = jdbc.queryForList("""
                    select code, data_scope, service, status
                      from iam_role
                     where id = ? and deleted_at is null
                    """, roleId);
            if (found.isEmpty()) {
                throw new ApiException(CommonErrors.REQUEST_NOT_FOUND);
            }
            Map<String, Object> role = found.get(0);
            String code = String.valueOf(role.get("code"));
            String dataScope = String.valueOf(role.get("data_scope"));
            boolean service = Boolean.TRUE.equals(role.get("service"));
            String status = String.valueOf(role.get("status"));
            if (!"ACTIVE".equals(status)) {
                throw new ApiException(CommonErrors.REQUEST_PRECONDITION_FAILED);
            }
            if (!actorSuperAdmin) {
                if (SUPER_ADMIN.equals(code) || service) {
                    throw new ApiException(CommonErrors.AUTH_FORBIDDEN);
                }
                if ("ALL".equals(dataScope) && !actorHasAllScope) {
                    throw new ApiException(CommonErrors.AUTH_FORBIDDEN);
                }
                List<String> rolePerms = assignments.permissionCodesOf(roleId);
                if (!actorPermissions.containsAll(rolePerms)) {
                    throw new ApiException(CommonErrors.AUTH_FORBIDDEN);
                }
            }
        }

        jdbc.update("delete from iam_user_role where user_id = ?", userId);
        for (UUID roleId : targetRoleIds) {
            jdbc.update("insert into iam_user_role (user_id, role_id, created_by) values (?, ?, ?)",
                    userId, roleId, actorId);
        }
    }

    private IamUser requireUserInScope(UUID actorId, UUID actorDeptId, UUID userId) {
        IamUser user = users.findById(userId)
                .filter(IamUser::isNotDeleted)
                .orElseThrow(() -> new ApiException(CommonErrors.IAM_USER_NOT_FOUND));
        DataScopeContext scope = scopeResolver.resolve(actorId, actorDeptId);
        if (!scope.allowsUser(user.getId(), user.getDeptId())) {
            throw new ApiException(CommonErrors.IAM_SCOPE_DENIED);
        }
        return user;
    }
}
