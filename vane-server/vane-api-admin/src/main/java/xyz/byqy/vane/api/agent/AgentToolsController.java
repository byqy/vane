package xyz.byqy.vane.api.agent;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;

/**
 * Agent 工具分发（ADR-030 P2 后续）：把官方 CLI / MCP server 从 jar 内分发出去。
 *
 * <p>两个脚本都是零依赖单文件（只用 Node 标准库），打包进
 * {@code resources/agent/} 随 jar 分发，版本与后端天然对齐。端点只需登录，
 * 不要求特殊权限码：脚本本身无敏感信息，安全边界在服务账号凭据与能力清单的权限过滤。</p>
 */
@RestController
@RequestMapping("/api/v1/agent/tools")
public class AgentToolsController {

    private static final Map<String, String> FILES = Map.of(
            "mcp-server", "agent/server.mjs",
            "cli", "agent/vane.mjs");

    @GetMapping("/{tool}")
    @PreAuthorize("@adminAccess.isAdminOrService(authentication)")
    public ResponseEntity<byte[]> download(@org.springframework.web.bind.annotation.PathVariable String tool) {
        String location = FILES.get(tool);
        if (location == null) {
            throw new ApiException(CommonErrors.REQUEST_NOT_FOUND, "未知工具：" + tool + "，可用：mcp-server、cli");
        }
        byte[] body;
        try (InputStream in = new ClassPathResource(location).getInputStream()) {
            body = in.readAllBytes();
        } catch (IOException e) {
            throw new ApiException(CommonErrors.REQUEST_NOT_FOUND, "工具脚本缺失：" + location);
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileOf(location) + "\"")
                .contentType(MediaType.parseMediaType("application/javascript;charset=UTF-8"))
                .body(body);
    }

    private static String fileOf(String location) {
        return location.substring(location.lastIndexOf('/') + 1);
    }
}
