package xyz.byqy.vane.system.infrastructure;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;

/**
 * 出站主机 SSRF 防护（docs/06 §5）：阻止 SMTP / 短信自定义 endpoint 访问
 * 环回、链路本地（如 169.254.169.254）、未指定地址或私网保留段。
 */
@Component
public class OutboundHostGuard {

    private final boolean allowPrivate;

    public OutboundHostGuard(@Value("${vane.security.allow-private-outbound:false}") boolean allowPrivate) {
        this.allowPrivate = allowPrivate;
    }

    /** 校验主机名或 IP；不安全时抛出 {@code VALIDATION.FAILED}。 */
    public void validateHost(String host) {
        if (host == null || host.isBlank()) {
            throw new ApiException(CommonErrors.VALIDATION_FAILED);
        }
        String trimmed = host.strip();
        if (trimmed.contains("\r") || trimmed.contains("\n") || trimmed.contains("@")) {
            throw new ApiException(CommonErrors.VALIDATION_FAILED);
        }
        if (allowPrivate) {
            return;
        }
        if ("localhost".equalsIgnoreCase(trimmed) || trimmed.toLowerCase(java.util.Locale.ROOT).endsWith(".local")) {
            throw new ApiException(CommonErrors.VALIDATION_INVALID);
        }
        // 仅在字面量 IP 或可解析域名时检查地址段；无法解析交由上层连通性测试报错
        try {
            InetAddress[] addresses = InetAddress.getAllByName(trimmed);
            for (InetAddress address : addresses) {
                if (isBlocked(address)) {
                    throw new ApiException(CommonErrors.VALIDATION_INVALID);
                }
            }
        } catch (UnknownHostException ignored) {
            // 域名暂不可解析不视为私网攻击
        }
    }

    /** 校验完整 URL 或 host 形式的厂商 endpoint。 */
    public void validateEndpoint(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            return;
        }
        String trimmed = endpoint.strip();
        if (trimmed.contains("://")) {
            URI uri = URI.create(trimmed);
            validateHost(uri.getHost());
        } else {
            validateHost(trimmed.split(":")[0]);
        }
    }

    static boolean isBlocked(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = address.getAddress();
        if (bytes.length == 4) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            // CGNAT 100.64.0.0/10
            if (b0 == 100 && b1 >= 64 && b1 <= 127) {
                return true;
            }
        } else if (address instanceof Inet6Address) {
            // Unique local fc00::/7
            int first = bytes[0] & 0xFF;
            if ((first & 0xFE) == 0xFC) {
                return true;
            }
        }
        return false;
    }
}
