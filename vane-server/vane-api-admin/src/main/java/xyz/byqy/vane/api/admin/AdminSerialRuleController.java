package xyz.byqy.vane.api.admin;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import xyz.byqy.vane.audit.api.Audit;
import xyz.byqy.vane.iam.api.security.AuthenticatedUser;
import xyz.byqy.vane.system.application.SerialNumberService;
import xyz.byqy.vane.system.application.SerialNumberService.SerialRuleView;

/**
 * 编号规则（ADM-07）：规则维护、预览与取号。
 *
 * <p>预览只读不递增序列；取号是写操作，会消耗一个序列值并计入审计。
 * 业务模块也可直接注入 {@link SerialNumberService#next(String)}，无需经由 HTTP。</p>
 */
@RestController
@RequestMapping("/api/v1/admin/serial-rules")
public class AdminSerialRuleController {

    public record CreateRequest(
            @NotBlank @Pattern(regexp = "[a-z][a-z0-9_.-]{1,63}") String ruleCode,
            @NotBlank @Size(max = 128) String pattern,
            @NotBlank @Pattern(regexp = "NONE|DAY|MONTH|YEAR") String resetPeriod) {
    }

    public record UpdateRequest(
            @NotBlank @Size(max = 128) String pattern,
            @NotBlank @Pattern(regexp = "NONE|DAY|MONTH|YEAR") String resetPeriod) {
    }

    public record NumberResponse(String value) {
    }

    private final SerialNumberService serials;

    public AdminSerialRuleController(SerialNumberService serials) {
        this.serials = serials;
    }

    @GetMapping
    @PreAuthorize("hasAuthority(T(xyz.byqy.vane.iam.domain.PermissionCatalog).SYSTEM_SERIAL.code)")
    public List<SerialRuleView> list() {
        return serials.list();
    }

    @PostMapping
    @PreAuthorize("hasAuthority(T(xyz.byqy.vane.iam.domain.PermissionCatalog).SYSTEM_SERIAL_CREATE.code)")
    @Audit(module = "serial", action = "create")
    public ResponseEntity<Void> create(@Valid @RequestBody CreateRequest request,
                                       @AuthenticationPrincipal AuthenticatedUser actor) {
        serials.create(request.ruleCode(), request.pattern(), request.resetPeriod(), actorId(actor));
        return ResponseEntity.created(URI.create("/api/v1/admin/serial-rules/" + request.ruleCode())).build();
    }

    @PatchMapping("/{code}")
    @PreAuthorize("hasAuthority(T(xyz.byqy.vane.iam.domain.PermissionCatalog).SYSTEM_SERIAL_UPDATE.code)")
    @Audit(module = "serial", action = "update")
    public ResponseEntity<Void> update(@PathVariable String code, @Valid @RequestBody UpdateRequest request,
                                       @AuthenticationPrincipal AuthenticatedUser actor) {
        serials.update(code, request.pattern(), request.resetPeriod(), actorId(actor));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{code}")
    @PreAuthorize("hasAuthority(T(xyz.byqy.vane.iam.domain.PermissionCatalog).SYSTEM_SERIAL_DELETE.code)")
    @Audit(module = "serial", action = "delete")
    public ResponseEntity<Void> delete(@PathVariable String code, @AuthenticationPrincipal AuthenticatedUser actor) {
        serials.delete(code, actorId(actor));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{code}/preview")
    @PreAuthorize("hasAuthority(T(xyz.byqy.vane.iam.domain.PermissionCatalog).SYSTEM_SERIAL.code)")
    public NumberResponse preview(@PathVariable String code) {
        return new NumberResponse(serials.preview(code));
    }

    @PostMapping("/{code}/next")
    @PreAuthorize("hasAuthority(T(xyz.byqy.vane.iam.domain.PermissionCatalog).SYSTEM_SERIAL_GENERATE.code)")
    @Audit(module = "serial", action = "next")
    public NumberResponse next(@PathVariable String code, @AuthenticationPrincipal AuthenticatedUser actor) {
        return new NumberResponse(serials.next(code, actorId(actor)));
    }

    private static UUID actorId(AuthenticatedUser actor) {
        return actor == null ? null : actor.id();
    }
}
