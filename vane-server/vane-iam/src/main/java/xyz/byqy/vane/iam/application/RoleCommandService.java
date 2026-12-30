package xyz.byqy.vane.iam.application;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import xyz.byqy.vane.common.audit.AuditContext;
import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;
import xyz.byqy.vane.iam.domain.IamRole;
import xyz.byqy.vane.iam.domain.IamRoleRepository;
import xyz.byqy.vane.iam.domain.PermissionCatalog;

/** 角色写操作（ADM-02）：内置角色不可删除，编码创建后不可变，禁止越权授权。 */
@Service
public class RoleCommandService {

    private static final String SUPER_ADMIN = "SUPER_ADMIN";

    private final IamRoleRepository roles;
    private final RoleAssignmentRepository assignments;
    private final RoleQueryService queries;

    public RoleCommandService(IamRoleRepository roles, RoleAssignmentRepository assignments,
                              RoleQueryService queries) {
        this.roles = roles;
        this.assignments = assignments;
        this.queries = queries;
    }

    @Transactional
    public RoleSummary create(UUID actorId, String code, String name, String dataScope, Boolean service) {
        if (!isSuperAdmin(actorId) && scopeRank(dataScope) > maxActorScopeRank(actorId)) {
            throw new ApiException(CommonErrors.AUTH_FORBIDDEN);
        }
        if (roles.existsByCodeAndDeletedAtIsNull(code)) {
            throw new ApiException(CommonErrors.IAM_ROLE_CODE_TAKEN);
        }
        IamRole role = IamRole.create(xyz.byqy.vane.common.id.UuidV7.next(), code, name, dataScope);
        if (Boolean.TRUE.equals(service)) {
            if (!isSuperAdmin(actorId)) {
                throw new ApiException(CommonErrors.AUTH_FORBIDDEN);
            }
            role.markService();
        }
        roles.save(role);
        return queries.toSummary(role);
    }

    @Transactional
    public RoleSummary update(UUID actorId, UUID id, String name, String dataScope, String status, int sortNo,
                              Boolean service) {
        IamRole role = requireRole(id);
        boolean superAdmin = isSuperAdmin(actorId);
        if (SUPER_ADMIN.equals(role.getCode())) {
            if ((dataScope != null && !role.getDataScope().equals(dataScope))
                    || (status != null && !role.getStatus().equals(status))) {
                throw new ApiException(CommonErrors.IAM_ROLE_BUILTIN_IMMUTABLE);
            }
        }
        if (role.isBuiltin() && !superAdmin) {
            throw new ApiException(CommonErrors.IAM_ROLE_BUILTIN_IMMUTABLE);
        }
        if (dataScope != null && !superAdmin && scopeRank(dataScope) > maxActorScopeRank(actorId)) {
            throw new ApiException(CommonErrors.AUTH_FORBIDDEN);
        }
        String previousScope = role.getDataScope();
        role.update(name, dataScope, status, sortNo);
        if (Boolean.TRUE.equals(service)) {
            if (!superAdmin) {
                throw new ApiException(CommonErrors.AUTH_FORBIDDEN);
            }
            role.markService();
        }
        roles.save(role);
        if ("CUSTOM".equals(previousScope) && !"CUSTOM".equals(role.getDataScope())) {
            assignments.replaceCustomDepts(id, List.of(), actorId);
        }
        return queries.toSummary(role);
    }

    @Transactional
    public void delete(UUID actorId, UUID id) {
        IamRole role = requireRole(id);
        if (role.isBuiltin()) {
            throw new ApiException(CommonErrors.IAM_ROLE_BUILTIN_IMMUTABLE);
        }
        if (!isSuperAdmin(actorId) && scopeRank(role.getDataScope()) > maxActorScopeRank(actorId)) {
            throw new ApiException(CommonErrors.AUTH_FORBIDDEN);
        }
        role.softDelete();
        roles.save(role);
        assignments.replacePermissions(id, List.of(), null);
        assignments.replaceCustomDepts(id, List.of(), null);
    }

    @Transactional
    public void assignPermissions(UUID id, Collection<String> permissionCodes, UUID actorId) {
        IamRole role = requireRole(id);
        if (SUPER_ADMIN.equals(role.getCode())) {
            throw new ApiException(CommonErrors.IAM_ROLE_BUILTIN_IMMUTABLE);
        }
        Set<String> unique = new HashSet<>(permissionCodes);
        boolean unknown = unique.stream().anyMatch(code -> !PermissionCatalog.exists(code));
        if (unknown) {
            throw new ApiException(CommonErrors.IAM_PERMISSION_NOT_FOUND);
        }
        if (!isSuperAdmin(actorId)) {
            if (role.isBuiltin()) {
                throw new ApiException(CommonErrors.IAM_ROLE_BUILTIN_IMMUTABLE);
            }
            Set<String> actorPermissions = Set.copyOf(assignments.permissionCodesOfUser(actorId));
            if (!actorPermissions.containsAll(unique)) {
                throw new ApiException(CommonErrors.AUTH_FORBIDDEN);
            }
        }
        List<String> before = assignments.permissionCodesOf(id);
        assignments.replacePermissions(id, unique, actorId);
        AuditContext.record(Map.of("permissionCodes", before),
                Map.of("permissionCodes", unique.stream().sorted().toList()), "permissionCodes");
    }

    @Transactional
    public void assignCustomDepts(UUID id, Collection<UUID> deptIds, UUID actorId) {
        IamRole role = requireRole(id);
        if (role.isBuiltin() && !isSuperAdmin(actorId)) {
            throw new ApiException(CommonErrors.IAM_ROLE_BUILTIN_IMMUTABLE);
        }
        if (!"CUSTOM".equals(role.getDataScope())) {
            throw new ApiException(CommonErrors.REQUEST_PRECONDITION_FAILED);
        }
        List<UUID> before = assignments.customDeptIdsOf(id);
        assignments.replaceCustomDepts(id, new HashSet<>(deptIds), actorId);
        AuditContext.record(Map.of("deptIds", before), Map.of("deptIds", deptIds.stream().sorted().toList()),
                "deptIds");
    }

    @Transactional(readOnly = true)
    public List<String> permissionCodes(UUID id) {
        requireRole(id);
        return assignments.permissionCodesOf(id);
    }

    @Transactional(readOnly = true)
    public List<UUID> customDeptIds(UUID id) {
        requireRole(id);
        return assignments.customDeptIdsOf(id);
    }

    private boolean isSuperAdmin(UUID actorId) {
        return actorId != null && roles.findRoleCodesByUserId(actorId).contains(SUPER_ADMIN);
    }

    private int maxActorScopeRank(UUID actorId) {
        if (actorId == null) {
            return 0;
        }
        return roles.findDataScopesByUserId(actorId).stream()
                .mapToInt(RoleCommandService::scopeRank)
                .max()
                .orElse(0);
    }

    private static int scopeRank(String dataScope) {
        if (dataScope == null) {
            return 0;
        }
        return switch (dataScope) {
            case "ALL" -> 4;
            case "DEPT_AND_CHILD" -> 3;
            case "DEPT", "CUSTOM" -> 2;
            case "SELF" -> 1;
            default -> 0;
        };
    }

    private IamRole requireRole(UUID id) {
        return roles.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ApiException(CommonErrors.IAM_ROLE_NOT_FOUND));
    }
}
