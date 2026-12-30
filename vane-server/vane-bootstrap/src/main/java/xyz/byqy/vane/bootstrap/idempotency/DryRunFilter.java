package xyz.byqy.vane.bootstrap.idempotency;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import xyz.byqy.vane.common.error.CommonErrors;
import xyz.byqy.vane.common.problem.ProblemDetailWriter;

/**
 * 演练模式（ADR-030 P2）：请求头 {@code X-Vane-Dry-Run: true} 时，整个请求在一个
 * 恒回滚的事务里执行——校验、权限、审计逻辑照常跑，**数据库写入最终回滚**。
 *
 * <p>认证、文件上传、公开端点、批量转发以及会触发外部副作用（测试/校验/发送/执行）的端点
 * 一律拒绝演练，防止绕过 Redis 令牌轮换、MFA 一次性校验或产生不可回滚的副作用。</p>
 */
public class DryRunFilter extends OncePerRequestFilter {

    /** 演练开关请求头。 */
    public static final String HEADER = "X-Vane-Dry-Run";

    /** 会改数据的 HTTP 方法。 */
    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private static final List<String> BLOCKED_PREFIXES = List.of(
            "/api/v1/auth/",
            "/api/v1/files",
            "/api/v1/public/",
            "/api/v1/agent/batch"
    );

    private static final List<String> BLOCKED_SUFFIXES = List.of(
            "/test",
            "/verify",
            "/send",
            "/run",
            "/reset-password",
            "/confirmations"
    );

    private final TransactionTemplate transaction;
    private final ProblemDetailWriter problemWriter;

    public DryRunFilter(PlatformTransactionManager transactionManager, ProblemDetailWriter problemWriter) {
        this.transaction = new TransactionTemplate(transactionManager);
        this.problemWriter = problemWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!isDryRun(request) || !WRITE_METHODS.contains(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }
        String path = request.getRequestURI();
        if (isBlocked(path) || !isAdminOrService()) {
            problemWriter.write(request, response, CommonErrors.REQUEST_MALFORMED);
            return;
        }
        // 告诉调用方：这次请求没有落库
        response.setHeader(HEADER, "true");
        try {
            transaction.executeWithoutResult(status -> {
                try {
                    chain.doFilter(request, response);
                } catch (IOException | ServletException e) {
                    throw new DryRunException(e);
                } finally {
                    status.setRollbackOnly();
                }
            });
        } catch (DryRunException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof IOException io) {
                throw io;
            }
            if (cause instanceof ServletException se) {
                throw se;
            }
            throw ex;
        }
    }

    private static boolean isBlocked(String path) {
        if (path == null) {
            return true;
        }
        for (String prefix : BLOCKED_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        for (String suffix : BLOCKED_SUFFIXES) {
            if (path.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAdminOrService() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && !auth.getAuthorities().isEmpty();
    }

    private boolean isDryRun(HttpServletRequest request) {
        return "true".equalsIgnoreCase(request.getHeader(HEADER));
    }

    /** 把过滤器链的受检异常包成运行时异常，交给外层还原。 */
    static final class DryRunException extends RuntimeException {
        DryRunException(Throwable cause) {
            super(cause);
        }
    }
}
