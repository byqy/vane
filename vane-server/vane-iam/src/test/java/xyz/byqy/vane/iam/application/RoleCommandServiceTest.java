package xyz.byqy.vane.iam.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;
import xyz.byqy.vane.iam.domain.IamRole;
import xyz.byqy.vane.iam.domain.IamRoleRepository;

class RoleCommandServiceTest {

    private static final UUID SUPER_ADMIN_ID = UUID.randomUUID();
    private static final UUID DEPT_ADMIN_ID = UUID.randomUUID();

    private final IamRoleRepository roles = mock(IamRoleRepository.class);
    private final RoleAssignmentRepository assignments = mock(RoleAssignmentRepository.class);
    private final RoleQueryService queries = mock(RoleQueryService.class);
    private final RoleCommandService service = new RoleCommandService(roles, assignments, queries);

    @BeforeEach
    void setUp() {
        when(roles.findRoleCodesByUserId(SUPER_ADMIN_ID)).thenReturn(List.of("SUPER_ADMIN"));
        when(roles.findRoleCodesByUserId(DEPT_ADMIN_ID)).thenReturn(List.of("ADMIN"));
        when(roles.findDataScopesByUserId(DEPT_ADMIN_ID)).thenReturn(List.of("DEPT_AND_CHILD"));
        when(assignments.permissionCodesOfUser(DEPT_ADMIN_ID)).thenReturn(List.of("system:user"));
    }

    @Test
    void createRejectsDuplicateCode() {
        when(roles.existsByCodeAndDeletedAtIsNull("DEPT_MGR")).thenReturn(true);

        assertThatThrownBy(() -> service.create(SUPER_ADMIN_ID, "DEPT_MGR", "部门经理", "DEPT", false))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(CommonErrors.IAM_ROLE_CODE_TAKEN);
    }

    @Test
    void createRejectsHigherDataScopeForNonSuperAdmin() {
        assertThatThrownBy(() -> service.create(DEPT_ADMIN_ID, "HIGH", "高权限", "ALL", false))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(CommonErrors.AUTH_FORBIDDEN);
    }

    @Test
    void softDeletesRoleAndClearsAssignments() {
        IamRole role = IamRole.create(UUID.randomUUID(), "DEPT_MGR", "部门经理", "DEPT");
        when(roles.findByIdAndDeletedAtIsNull(role.getId())).thenReturn(Optional.of(role));

        service.delete(SUPER_ADMIN_ID, role.getId());

        assertThat(role.isDeleted()).isTrue();
        verify(assignments).replacePermissions(role.getId(), List.of(), null);
        verify(assignments).replaceCustomDepts(role.getId(), List.of(), null);
    }

    @Test
    void assignPermissionsRejectsUnknownCode() {
        IamRole role = IamRole.create(UUID.randomUUID(), "DEPT_MGR", "部门经理", "DEPT");
        when(roles.findByIdAndDeletedAtIsNull(role.getId())).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.assignPermissions(role.getId(), List.of("system:not-exist"), SUPER_ADMIN_ID))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(CommonErrors.IAM_PERMISSION_NOT_FOUND);
        verify(assignments, never()).replacePermissions(any(), any(), any());
    }

    @Test
    void assignPermissionsRejectsPrivilegeEscalation() {
        IamRole role = IamRole.create(UUID.randomUUID(), "DEPT_MGR", "部门经理", "DEPT");
        when(roles.findByIdAndDeletedAtIsNull(role.getId())).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.assignPermissions(role.getId(),
                List.of("system:user", "system:role:assign"), DEPT_ADMIN_ID))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(CommonErrors.AUTH_FORBIDDEN);
        verify(assignments, never()).replacePermissions(any(), any(), any());
    }

    @Test
    void assignPermissionsAcceptsCatalogCodes() {
        IamRole role = IamRole.create(UUID.randomUUID(), "DEPT_MGR", "部门经理", "DEPT");
        when(roles.findByIdAndDeletedAtIsNull(role.getId())).thenReturn(Optional.of(role));

        service.assignPermissions(role.getId(), List.of("system:user", "system:user:create"), SUPER_ADMIN_ID);

        verify(assignments).replacePermissions(role.getId(),
                Set.of("system:user", "system:user:create"),
                SUPER_ADMIN_ID);
    }

    @Test
    void updateLeavingCustomScopeClearsCustomDepts() {
        IamRole role = IamRole.create(UUID.randomUUID(), "CUSTOM_ROLE", "自定义", "CUSTOM");
        when(roles.findByIdAndDeletedAtIsNull(role.getId())).thenReturn(Optional.of(role));

        service.update(SUPER_ADMIN_ID, role.getId(), "自定义", "DEPT", "ACTIVE", 0, false);

        verify(assignments).replaceCustomDepts(role.getId(), List.of(), SUPER_ADMIN_ID);
    }

    @Test
    void customDeptsRequireCustomDataScope() {
        IamRole role = IamRole.create(UUID.randomUUID(), "DEPT_MGR", "部门经理", "DEPT");
        when(roles.findByIdAndDeletedAtIsNull(role.getId())).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.assignCustomDepts(role.getId(), List.of(UUID.randomUUID()), SUPER_ADMIN_ID))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(CommonErrors.REQUEST_PRECONDITION_FAILED);

        verify(assignments, never()).replaceCustomDepts(any(), any(), any());
    }

    @Test
    void missingRoleBecomesNotFound() {
        UUID id = UUID.randomUUID();
        when(roles.findByIdAndDeletedAtIsNull(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(SUPER_ADMIN_ID, id, "x", null, null, 0, null))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(CommonErrors.IAM_ROLE_NOT_FOUND);
    }
}
