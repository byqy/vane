package xyz.byqy.vane.iam.application;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import xyz.byqy.vane.common.audit.AuditContext;
import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;
import xyz.byqy.vane.iam.domain.IamRefreshTokenRepository;
import xyz.byqy.vane.iam.domain.IamUser;
import xyz.byqy.vane.iam.domain.IamUserRepository;

/** 用户写操作（ADM-01）。软删除保留登录名可复用（部分唯一索引只约束未删除行）。 */
@Service
public class UserCommandService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final IamUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final UserSummaryAssembler assembler;
    private final DataScopeResolver scopeResolver;
    private final IamRefreshTokenRepository refreshTokens;
    private final AccessTokenStore accessTokens;

    public UserCommandService(IamUserRepository users, PasswordEncoder passwordEncoder,
                              UserSummaryAssembler assembler, DataScopeResolver scopeResolver,
                              IamRefreshTokenRepository refreshTokens, AccessTokenStore accessTokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.assembler = assembler;
        this.scopeResolver = scopeResolver;
        this.refreshTokens = refreshTokens;
        this.accessTokens = accessTokens;
    }

    @Transactional
    public UserSummary create(UUID actorId, UUID actorDeptId,
                              String username, String rawPassword, String nickname, UUID deptId) {
        DataScopeContext scope = scopeResolver.resolve(actorId, actorDeptId);
        if (!scope.allowsDept(deptId)) {
            throw new ApiException(CommonErrors.IAM_SCOPE_DENIED);
        }
        if (users.existsByUsernameAndDeletedAtIsNull(username)) {
            throw new ApiException(CommonErrors.IAM_USER_USERNAME_TAKEN);
        }
        IamUser user = IamUser.create(xyz.byqy.vane.common.id.UuidV7.next(), username, passwordEncoder.encode(rawPassword),
                deptId, "ACTIVE");
        user.updateProfile(nickname, deptId, "ACTIVE");
        users.save(user);
        return toSummary(user);
    }

    @Transactional(readOnly = true)
    public UserSummary get(UUID actorId, UUID actorDeptId, UUID id) {
        IamUser user = requireUserInScope(actorId, actorDeptId, id);
        return toSummary(user);
    }

    @Transactional
    public UserSummary update(UUID actorId, UUID actorDeptId,
                              UUID id, long expectedVersion, String nickname, UUID deptId, String status) {
        DataScopeContext scope = scopeResolver.resolve(actorId, actorDeptId);
        IamUser user = requireActiveUser(id);
        if (!scope.allowsUser(user.getId(), user.getDeptId())) {
            throw new ApiException(CommonErrors.IAM_SCOPE_DENIED);
        }
        if (deptId != null && !scope.allowsDept(deptId)) {
            throw new ApiException(CommonErrors.IAM_SCOPE_DENIED);
        }
        if (user.getVersion() != expectedVersion) {
            throw new ApiException(CommonErrors.REQUEST_PRECONDITION_FAILED);
        }
        Map<String, Object> before = Map.of("nickname", String.valueOf(user.getNickname()),
                "deptId", String.valueOf(user.getDeptId()), "status", user.getStatus());
        user.updateProfile(nickname, deptId, status);
        users.save(user);
        if ("DISABLED".equals(user.getStatus())) {
            revokeSessions(id);
        }
        Map<String, Object> after = Map.of("nickname", String.valueOf(user.getNickname()),
                "deptId", String.valueOf(user.getDeptId()), "status", user.getStatus());
        AuditContext.record(before, after, "nickname", "deptId", "status");
        return toSummary(user);
    }

    @Transactional
    public void delete(UUID actorId, UUID actorDeptId, UUID id) {
        IamUser user = requireUserInScope(actorId, actorDeptId, id);
        AuditContext.recordDeleted(Map.of("username", user.getUsername(), "status", user.getStatus()),
                "username", "status");
        user.softDelete();
        users.save(user);
        revokeSessions(id);
    }

    /** 重置密码：生成随机密码，仅本次返回；同时撤销该用户所有在线会话。 */
    @Transactional
    public String resetPassword(UUID actorId, UUID actorDeptId, UUID id) {
        IamUser user = requireUserInScope(actorId, actorDeptId, id);
        byte[] bytes = new byte[12];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        user.changePassword(passwordEncoder.encode(raw));
        users.save(user);
        revokeSessions(id);
        AuditContext.record(Map.of("passwordChanged", false), Map.of("passwordChanged", true),
                "passwordChanged");
        return raw;
    }

    private IamUser requireActiveUser(UUID id) {
        return users.findById(id)
                .filter(IamUser::isNotDeleted)
                .orElseThrow(() -> new ApiException(CommonErrors.IAM_USER_NOT_FOUND));
    }

    private IamUser requireUserInScope(UUID actorId, UUID actorDeptId, UUID id) {
        IamUser user = requireActiveUser(id);
        DataScopeContext scope = scopeResolver.resolve(actorId, actorDeptId);
        if (!scope.allowsUser(user.getId(), user.getDeptId())) {
            throw new ApiException(CommonErrors.IAM_SCOPE_DENIED);
        }
        return user;
    }

    private void revokeSessions(UUID userId) {
        refreshTokens.revokeAllByUserId(userId, Instant.now());
        accessTokens.revokeAllForUser(userId);
    }

    private UserSummary toSummary(IamUser user) {
        return assembler.assemble(user);
    }
}
