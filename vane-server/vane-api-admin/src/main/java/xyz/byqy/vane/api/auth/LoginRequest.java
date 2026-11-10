package xyz.byqy.vane.api.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * 登录请求。{@code rememberMe} 缺省（null）视为 true，兼容既有客户端：
 * true 下发 7 天持久 Cookie，false 下发会话级 Cookie（关闭浏览器即失效）。
 */
public record LoginRequest(@NotBlank String username, @NotBlank String password, Boolean rememberMe) {
}
