package xyz.byqy.vane.api.auth;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/** 门户公开账号接口（ADR-031、03 §14）：匿名可用，验证码发送复用 /auth/sms-code/send。 */
@RestController
@RequestMapping("/api/v1/auth")
public class PortalAccountController {

    private final PortalAccountService accounts;

    public PortalAccountController(PortalAccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/register")
    public ResponseEntity<Void> register(@Valid @RequestBody RegisterRequest request) {
        UUID id = accounts.register(request.username(), request.password(), request.phone(),
                request.code(), request.email(), request.locale());
        return ResponseEntity.created(URI.create("/api/v1/admin/users/" + id)).build();
    }

    @PostMapping("/password/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        accounts.resetPassword(request.username(), request.phone(), request.code(), request.newPassword());
    }

    /**
     * 手机号与验证码为选填：未填手机号时跳过短信验证；填写手机号则必须提供有效验证码。
     * 找回密码仍要求手机号 + 验证码（无手机号账号不能自助找回，见 ADR-032）。
     */
    public record RegisterRequest(@NotBlank String username,
                                  @NotBlank String password,
                                  String phone,
                                  String code,
                                  String email,
                                  String locale) {
    }

    public record ResetPasswordRequest(@NotBlank String username,
                                      @NotBlank String phone,
                                      @NotBlank String code,
                                      @NotBlank String newPassword) {
    }
}
