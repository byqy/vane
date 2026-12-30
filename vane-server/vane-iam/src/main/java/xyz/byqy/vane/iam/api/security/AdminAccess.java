package xyz.byqy.vane.iam.api.security;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * 后台/服务账号访问判断（隔离门户自助注册用户 {@code PORTAL_MEMBER}，后者无任何后台权限码）。
 */
@Component("adminAccess")
public class AdminAccess {

    public boolean isAdminOrService(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !authentication.getAuthorities().isEmpty();
    }
}
