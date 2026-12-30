package xyz.byqy.vane.api.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;
import xyz.byqy.vane.iam.application.AccessTokenStore;
import xyz.byqy.vane.iam.domain.IamRefreshToken;
import xyz.byqy.vane.iam.domain.IamRefreshTokenRepository;
import xyz.byqy.vane.iam.domain.IamUser;
import xyz.byqy.vane.iam.domain.IamUserRepository;

/**
 * 个人中心（ADR-031 评审结论 4、PTL-05/06）：会话设备管理与账号注销。
 *
 * <p>一个登录族（family）对应一台设备上的一次登录，refresh 轮换会不断产生新令牌但族不变；
 * 因此会话列表按族聚合、取每族最新一条可用令牌展示。撤销按族执行，与 {@code /auth/logout}
 * 的族撤销语义一致。注销会同时软删除账号、清除联系信息并撤销全部会话。</p>
 */
@Service
public class MeAccountService {

    /** 与 AuthController 保持一致：持久 / 会话级 × 生产 / 本地四种 Cookie 名。 */
    private static final Set<String> REFRESH_COOKIES = Set.of(
            AuthController.SECURE_REFRESH_COOKIE, AuthController.DEV_REFRESH_COOKIE,
            AuthController.SECURE_SESSION_COOKIE, AuthController.DEV_SESSION_COOKIE);

    private final IamUserRepository users;
    private final IamRefreshTokenRepository tokens;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final AccessTokenStore accessTokens;

    public MeAccountService(IamUserRepository users, IamRefreshTokenRepository tokens,
                            JdbcTemplate jdbc, PasswordEncoder encoder,
                            AccessTokenStore accessTokens) {
        this.users = users;
        this.tokens = tokens;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.accessTokens = accessTokens;
    }

    /** 活跃会话族；current 由本次请求携带的 refresh Cookie 反查，避免把设备 ID 当身份。 */
    public List<SessionView> sessions(UUID userId, HttpServletRequest request) {
        Instant now = Instant.now();
        UUID currentFamily = currentFamily(request);
        Map<UUID, IamRefreshToken> latest = new LinkedHashMap<>();
        for (IamRefreshToken token : tokens.findByUserIdAndRevokedAtIsNull(userId)) {
            if (!token.isUsable(now)) {
                continue;
            }
            IamRefreshToken previous = latest.get(token.getFamilyId());
            if (previous == null || token.getIssuedAt().isAfter(previous.getIssuedAt())) {
                latest.put(token.getFamilyId(), token);
            }
        }
        List<SessionView> views = new ArrayList<>();
        for (IamRefreshToken token : latest.values()) {
            views.add(new SessionView(token.getFamilyId(), token.getClientType(), token.getDeviceId(),
                    token.getUserAgent(), token.getIp(), token.getIssuedAt(), token.getExpiresAt(),
                    token.getFamilyId().equals(currentFamily)));
        }
        return views;
    }

    /** 撤销单个设备；族不属于本人或已失效时按 404 处理，不泄露他人会话信息。 */
    @Transactional
    public void revokeSession(UUID userId, UUID familyId) {
        Instant now = Instant.now();
        boolean owned = tokens.findByUserIdAndRevokedAtIsNull(userId).stream()
                .anyMatch(token -> token.getFamilyId().equals(familyId) && token.isUsable(now));
        if (!owned) {
            throw new ApiException(CommonErrors.REQUEST_NOT_FOUND);
        }
        tokens.revokeFamily(familyId, now);
    }

    /**
     * 自助注销（仅门户会员）：校验当前密码，状态置 DISABLED 并软删除（deleted_at 区分注销与管理员禁用），
     * 清空邮箱 / 手机 / 昵称 / 偏好，撤销全部 refresh 族。用户名保留但不可再被注册。
     */
    @Transactional
    public void closeAccount(UUID userId, String password) {
        IamUser user = users.findById(userId)
                .filter(IamUser::isNotDeleted)
                .orElseThrow(() -> new ApiException(CommonErrors.AUTH_TOKEN_INVALID));
        if (password == null || !encoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(CommonErrors.AUTH_PASSWORD_MISMATCH);
        }
        // 后台账号必须走管理端禁用，避免管理员在门户误注销导致系统失去管理入口
        Long otherRoles = jdbc.queryForObject("""
                select count(*) from iam_user_role ur
                  join iam_role r on r.id = ur.role_id
                 where ur.user_id = ? and r.code <> 'PORTAL_MEMBER' and r.deleted_at is null
                """, Long.class, userId);
        if (otherRoles != null && otherRoles > 0) {
            throw new ApiException(CommonErrors.AUTH_FORBIDDEN);
        }

        user.updateProfile(null, null, "DISABLED");
        user.softDelete();
        users.saveAndFlush(user);
        jdbc.update("""
                update iam_user set email = null, phone = null, nickname = null,
                                    locale = null, timezone = null
                 where id = ?
                """, userId);
        jdbc.update("update iam_refresh_token set revoked_at = now() where user_id = ? and revoked_at is null",
                userId);
        accessTokens.revokeAllForUser(userId);
    }

    private UUID currentFamily(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (!REFRESH_COOKIES.contains(cookie.getName())) {
                continue;
            }
            List<UUID> families = jdbc.query(
                    "select family_id from iam_refresh_token where token_hash = ?",
                    (rs, rowNum) -> rs.getObject("family_id", UUID.class), sha256Hex(cookie.getValue()));
            if (!families.isEmpty()) {
                return families.get(0);
            }
        }
        return null;
    }

    private static String sha256Hex(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    /** 03 §14：会话视图。ip 为 inet 列的字符串形式，前端只做展示。 */
    public record SessionView(UUID familyId, String clientType, String deviceId, String userAgent,
                              String ip, Instant issuedAt, Instant expiresAt, boolean current) {
    }
}
