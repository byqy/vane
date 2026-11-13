package xyz.byqy.vane.api.auth;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import xyz.byqy.vane.api.auth.MeAccountService.SessionView;
import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;
import xyz.byqy.vane.iam.api.security.AuthenticatedUser;

/** 个人中心接口（ADR-031 评审结论 4）：仅本人可调用，无权限码要求。 */
@RestController
@RequestMapping("/api/v1/auth")
public class MeAccountController {

    private final MeAccountService accounts;

    public MeAccountController(MeAccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/sessions")
    public List<SessionView> sessions(@AuthenticationPrincipal AuthenticatedUser user,
                                      HttpServletRequest request) {
        return accounts.sessions(requireUser(user), request);
    }

    @DeleteMapping("/sessions/{familyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeSession(@AuthenticationPrincipal AuthenticatedUser user,
                              @PathVariable UUID familyId) {
        accounts.revokeSession(requireUser(user), familyId);
    }

    @PostMapping("/account/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void closeAccount(@AuthenticationPrincipal AuthenticatedUser user,
                             @Valid @RequestBody CloseAccountRequest request) {
        accounts.closeAccount(requireUser(user), request.password());
    }

    private static UUID requireUser(AuthenticatedUser user) {
        if (user == null) {
            throw new ApiException(CommonErrors.AUTH_TOKEN_INVALID);
        }
        return user.id();
    }

    /** 注销只校验密码；用户名二次确认在门户界面完成，避免新增错误码。 */
    public record CloseAccountRequest(@NotBlank String password) {
    }
}
