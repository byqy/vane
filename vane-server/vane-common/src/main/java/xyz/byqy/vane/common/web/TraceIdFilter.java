package xyz.byqy.vane.common.web;

import java.io.IOException;
import java.util.regex.Pattern;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 解析 W3C {@code traceparent} 或校验后的 {@code X-Request-Id}，写入 MDC 与请求属性并回写响应头。
 * 拒绝非法/过长的客户端请求头，防止日志注入。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    private static final String TRACEPARENT = "traceparent";
    private static final Pattern SAFE_REQUEST_ID = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");
    private static final Pattern W3C_TRACEPARENT = Pattern.compile("^[0-9a-f]{2}-([0-9a-f]{32})-[0-9a-f]{16}-[0-9a-f]{2}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String traceId = resolveTraceId(request);
        MDC.put(TraceId.MDC_KEY, traceId);
        request.setAttribute(TraceId.REQUEST_ATTR, traceId);
        response.setHeader(TraceId.HEADER, traceId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(TraceId.MDC_KEY);
        }
    }

    private static String resolveTraceId(HttpServletRequest request) {
        String traceparent = request.getHeader(TRACEPARENT);
        if (traceparent != null && !traceparent.isBlank()) {
            var matcher = W3C_TRACEPARENT.matcher(traceparent.trim().toLowerCase(java.util.Locale.ROOT));
            if (matcher.matches()) {
                return matcher.group(1);
            }
        }
        String incoming = request.getHeader(TraceId.HEADER);
        if (incoming != null) {
            String trimmed = incoming.trim();
            if (SAFE_REQUEST_ID.matcher(trimmed).matches()) {
                return trimmed;
            }
        }
        return TraceId.generate();
    }
}
