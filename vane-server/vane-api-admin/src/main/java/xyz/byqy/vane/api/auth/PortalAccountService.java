package xyz.byqy.vane.api.auth;

import java.util.List;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;
import xyz.byqy.vane.iam.application.AccessTokenStore;
import xyz.byqy.vane.iam.domain.IamUser;
import xyz.byqy.vane.iam.domain.IamUserRepository;
import xyz.byqy.vane.system.application.SmsPhoneValidator;
import xyz.byqy.vane.system.application.SmsVerificationService;
import xyz.byqy.vane.system.application.SysConfigService;

/**
 * 门户公开账号流程（ADR-031）：注册与短信验证码找回密码。
 *
 * <p>与后台账号共用 {@code iam_user}，但注册用户只绑定 PORTAL_MEMBER 角色（零权限码）
 * 与 PORTAL 部门；注册默认关闭，由系统参数 {@code portal.register.enabled} 控制。
 * 手机号与邮箱均为选填：填写手机号时仍须短信验证码，未填写则跳过验证且手机号存 NULL
 * （ADR-032）；这类账号无法使用短信找回密码。找回密码对「账号不存在」与「手机号不匹配」
 * 返回同一错误码，避免账号枚举。</p>
 */
@Service
public class PortalAccountService {

    private static final String REGISTER_SCENE = "REGISTER";
    private static final String RESET_SCENE = "RESET_PASSWORD";

    private final SysConfigService configs;
    private final SmsVerificationService verification;
    private final SmsPhoneValidator phones;
    private final IamUserRepository users;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final AccessTokenStore accessTokens;

    public PortalAccountService(SysConfigService configs, SmsVerificationService verification,
                                SmsPhoneValidator phones, IamUserRepository users,
                                JdbcTemplate jdbc, PasswordEncoder encoder,
                                AccessTokenStore accessTokens) {
        this.configs = configs;
        this.verification = verification;
        this.phones = phones;
        this.users = users;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.accessTokens = accessTokens;
    }

    @Transactional
    public UUID register(String username, String password, String phone, String code,
                         String email, String locale) {
        requireRegistrationEnabled();
        checkPasswordPolicy(password);

        // 先校验唯一性，再消耗验证码，避免 409 冲突白白作废有效验证码
        String e164 = hasText(phone) ? phones.normalize(phone).e164() : null;
        if (count("select count(*) from iam_user where username = ?", username) > 0) {
            throw new ApiException(CommonErrors.AUTH_REGISTER_USERNAME_TAKEN);
        }
        String normalizedEmail = blankToNull(email);
        if (normalizedEmail != null && count("select count(*) from iam_user where email = ? and deleted_at is null",
                normalizedEmail) > 0) {
            throw new ApiException(CommonErrors.AUTH_REGISTER_EMAIL_TAKEN);
        }
        if (e164 != null && count("select count(*) from iam_user where phone = ? and deleted_at is null", e164) > 0) {
            throw new ApiException(CommonErrors.AUTH_REGISTER_PHONE_TAKEN);
        }
        if (e164 != null) {
            verification.verify(REGISTER_SCENE, phone, code);
        }

        UUID roleId = requiredId("select id from iam_role where code = 'PORTAL_MEMBER' and deleted_at is null");
        UUID deptId = requiredId("select id from iam_dept where code = 'PORTAL' and deleted_at is null");

        IamUser user = IamUser.create(UUID.randomUUID(), username, encoder.encode(password), deptId, "ACTIVE");
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(CommonErrors.AUTH_REGISTER_USERNAME_TAKEN);
        }
        UUID id = user.getId();
        try {
            jdbc.update("""
                    update iam_user set phone = ?, email = ?, locale = ?, must_change_password = false
                     where id = ?
                    """, e164, normalizedEmail, blankToNull(locale), id);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(CommonErrors.AUTH_REGISTER_PHONE_TAKEN);
        }
        jdbc.update("insert into iam_user_role (user_id, role_id) values (?, ?)", id, roleId);
        return id;
    }

    @Transactional
    public void resetPassword(String username, String phone, String code, String newPassword) {
        checkPasswordPolicy(newPassword);
        verification.verify(RESET_SCENE, phone, code);
        String e164 = phones.normalize(phone).e164();

        List<UUID> matched = jdbc.query("""
                select id from iam_user where username = ? and phone = ? and deleted_at is null
                """, (rs, rowNum) -> rs.getObject("id", UUID.class), username, e164);
        if (matched.isEmpty()) {
            throw new ApiException(CommonErrors.AUTH_PASSWORD_RESET_FAILED);
        }
        IamUser user = users.findById(matched.get(0))
                .filter(IamUser::isNotDeleted)
                .orElseThrow(() -> new ApiException(CommonErrors.AUTH_PASSWORD_RESET_FAILED));
        if (encoder.matches(newPassword, user.getPasswordHash())) {
            throw new ApiException(CommonErrors.AUTH_PASSWORD_UNCHANGED);
        }

        user.changePasswordBySelf(encoder.encode(newPassword));
        users.save(user);
        // 重置成功后旧会话全部失效（含在线 access 令牌），避免已泄露的令牌继续使用
        jdbc.update("update iam_refresh_token set revoked_at = now() where user_id = ? and revoked_at is null",
                user.getId());
        accessTokens.revokeAllForUser(user.getId());
    }

    private void requireRegistrationEnabled() {
        boolean enabled = Boolean.parseBoolean(configs.getString("portal.register.enabled", "false"));
        if (!enabled) {
            throw new ApiException(CommonErrors.AUTH_REGISTER_DISABLED);
        }
    }

    private void checkPasswordPolicy(String password) {
        int minLength = configs.getInt("security.password.min-length", 6);
        if (password == null || password.length() < minLength) {
            throw new ApiException(CommonErrors.AUTH_PASSWORD_POLICY);
        }
    }

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }

    private UUID requiredId(String sql) {
        List<UUID> ids = jdbc.query(sql, (rs, rowNum) -> rs.getObject("id", UUID.class));
        if (ids.isEmpty()) {
            throw new ApiException(CommonErrors.AUTH_REGISTER_DISABLED);
        }
        return ids.get(0);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
