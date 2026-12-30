package xyz.byqy.vane.api.agent;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import jakarta.servlet.http.HttpServletRequest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;
import xyz.byqy.vane.common.error.ErrorCode;

/**
 * 批量端点（ADR-030 P1）：一次提交多个写操作，逐项返回结果。
 *
 * <p>仅允许后台/服务账号调用；子请求路径严格校验并归一化，禁止穿越、递归调用或伪造请求头。</p>
 */
@RestController
@RequestMapping("/api/v1/agent")
public class AgentBatchController {

    private static final int MAX_OPERATIONS = 20;
    private static final Set<String> ALLOWED_METHODS = Set.of("POST", "PATCH", "PUT", "DELETE");
    private static final List<String> BLOCKED_PREFIXES =
            List.of("/api/v1/agent/", "/api/v1/auth/", "/api/v1/public/sms/");
    private static final Set<String> ALLOWED_FORWARD_HEADERS = Set.of(
            "idempotency-key",
            "if-match",
            "x-vane-confirm",
            "x-vane-dry-run",
            "accept-language"
    );

    private final LocalServerPortHolder portHolder;
    private final ObjectMapper mapper;
    private final RestClient client;

    public AgentBatchController(LocalServerPortHolder portHolder, ObjectMapper mapper) {
        this.portHolder = portHolder;
        this.mapper = mapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @PostMapping("/batch")
    @PreAuthorize("@adminAccess.isAdminOrService(authentication)")
    public ResponseEntity<BatchResult> batch(@RequestBody BatchRequest request,
                                             @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                             HttpServletRequest servletRequest) {
        if (request == null || request.operations() == null || request.operations().isEmpty()) {
            throw new ApiException(CommonErrors.REQUEST_MALFORMED);
        }
        if (request.operations().size() > MAX_OPERATIONS) {
            throw new ApiException(CommonErrors.REQUEST_MALFORMED);
        }
        List<BatchResult.ItemResult> results = new ArrayList<>(request.operations().size());
        int succeeded = 0;
        String traceId = servletRequest.getHeader("X-Request-Id");
        for (BatchRequest.Item item : request.operations()) {
            BatchResult.ItemResult result = execute(item, authorization, traceId);
            results.add(result);
            if (result.status() >= 200 && result.status() < 300) {
                succeeded++;
            }
        }
        BatchResult body = new BatchResult(results.size(), succeeded, results.size() - succeeded, results);
        return ResponseEntity.ok(body);
    }

    private BatchResult.ItemResult execute(BatchRequest.Item item, String authorization, String traceId) {
        String invalid = validate(item);
        if (invalid != null) {
            JsonNode problem = problemNode(CommonErrors.REQUEST_MALFORMED, invalid, traceId);
            return new BatchResult.ItemResult(item == null ? null : item.id(), 400, problem,
                    CommonErrors.REQUEST_MALFORMED.action().name(), false);
        }
        HttpMethod method = HttpMethod.valueOf(item.method().toUpperCase(Locale.ROOT));
        try {
            RestClient.RequestBodySpec spec = client.method(method)
                    .uri(portHolder.baseUrl() + item.path())
                    .headers(headers -> {
                        if (authorization != null) {
                            headers.set(HttpHeaders.AUTHORIZATION, authorization);
                        }
                        if (traceId != null) {
                            headers.set("X-Request-Id", traceId);
                        }
                        if (item.headers() != null) {
                            item.headers().forEach((name, value) -> {
                                if (name != null && value != null
                                        && ALLOWED_FORWARD_HEADERS.contains(name.toLowerCase(Locale.ROOT))) {
                                    headers.set(name, value);
                                }
                            });
                        }
                    });
            if (item.body() != null && !item.body().isNull()) {
                spec.contentType(MediaType.APPLICATION_JSON).body(item.body());
            }
            return spec.exchange((request, response) -> {
                String raw = readBody(response.getBody());
                return new BatchResult.ItemResult(
                        item.id(),
                        response.getStatusCode().value(),
                        parse(raw),
                        actionOf(raw),
                        "true".equalsIgnoreCase(response.getHeaders().getFirst("Idempotent-Replayed")));
            });
        } catch (RuntimeException e) {
            JsonNode problem = problemNode(CommonErrors.SYS_DEPENDENCY_UNAVAILABLE,
                    "Batch sub-request execution failed", traceId);
            return new BatchResult.ItemResult(item.id(), 502, problem,
                    CommonErrors.SYS_DEPENDENCY_UNAVAILABLE.action().name(), false);
        }
    }

    /** 校验单项，返回 null 表示通过，否则返回失败原因。 */
    public static String validate(BatchRequest.Item item) {
        if (item == null || item.path() == null || item.method() == null) {
            return "Missing method or path";
        }
        String method = item.method().toUpperCase(Locale.ROOT);
        if (!ALLOWED_METHODS.contains(method)) {
            return "Only POST/PATCH/PUT/DELETE are allowed";
        }
        String rawPath = item.path();
        String lower = rawPath.toLowerCase(Locale.ROOT);
        if (!rawPath.startsWith("/api/v1/")
                || rawPath.contains("..")
                || rawPath.contains("\\")
                || rawPath.contains("#")
                || rawPath.contains("//")
                || rawPath.contains("@")
                || lower.contains("%2e")
                || lower.contains("%2f")
                || lower.contains("%5c")) {
            return "Invalid sub-request path";
        }
        final URI parsed;
        try {
            parsed = URI.create(rawPath).normalize();
        } catch (IllegalArgumentException e) {
            return "Invalid sub-request URI";
        }
        if (parsed.isAbsolute() || parsed.getAuthority() != null || parsed.getPath() == null) {
            return "Sub-request must be a relative path";
        }
        String normalizedPath = parsed.getPath();
        if (!normalizedPath.startsWith("/api/v1/")) {
            return "Sub-request path must start with /api/v1/";
        }
        for (String blocked : BLOCKED_PREFIXES) {
            if (normalizedPath.startsWith(blocked)) {
                return "Blocked sub-request prefix";
            }
        }
        return null;
    }

    private JsonNode problemNode(ErrorCode code, String detail, String traceId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", code.type().uri());
        body.put("title", code.type().name());
        body.put("status", code.status().value());
        body.put("detail", detail);
        body.put("code", code.code());
        body.put("action", code.action().name());
        body.put("retryable", code.retryable());
        if (traceId != null && !traceId.isBlank()) {
            body.put("traceId", traceId);
        }
        return mapper.valueToTree(body);
    }

    private static String readBody(java.io.InputStream stream) {
        if (stream == null) {
            return "";
        }
        try {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    private JsonNode parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return mapper.readTree(raw);
        } catch (RuntimeException e) {
            return mapper.getNodeFactory().stringNode(raw);
        }
    }

    private String actionOf(String raw) {
        JsonNode node = parse(raw);
        if (node != null && node.isObject() && node.has("action")) {
            return node.get("action").asString();
        }
        return null;
    }

    /** 批量请求。 */
    public record BatchRequest(List<Item> operations) {
        public record Item(String id, String method, String path, Map<String, String> headers, JsonNode body) {
        }
    }

    /** 批量结果。 */
    public record BatchResult(int total, int succeeded, int failed, List<ItemResult> results) {
        public record ItemResult(String id, int status, JsonNode body, String action, boolean replayed) {
        }
    }
}
