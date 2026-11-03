package xyz.byqy.vane.bootstrap;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * jar 内分发的 Agent 工具脚本必须与 tools/ 源文件保持一致（方案 3：随 jar 分发）。
 * 源文件更新后忘记重新拷贝会被这里拦住。
 */
class AgentToolsSyncTest {

    private static final Path MODULE_DIR = detectModuleDir();

    private static Path detectModuleDir() {
        Path cwd = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        return cwd.endsWith("vane-bootstrap") ? cwd : cwd.resolve("vane-bootstrap").normalize();
    }

    private static Path repoTool(String relative) {
        // 单模块跑测试时 user.dir 就是 vane-bootstrap；仓库根在其上两级
        Path candidate = MODULE_DIR.resolve("../../tools").resolve(relative).normalize();
        return Files.exists(candidate) ? candidate : Path.of("..", "tools").resolve(relative).normalize();
    }

    @Test
    @EnabledIf("toolsDirectoryExists")
    void packagedAgentToolsMatchTheSources() throws Exception {
        assertSameFile("agent/server.mjs", "vane-mcp/server.mjs");
        assertSameFile("agent/vane.mjs", "vane-cli/vane.mjs");
    }

    private void assertSameFile(String packaged, String source) throws Exception {
        Path packagedPath = MODULE_DIR.resolve("src/main/resources").resolve(packaged);
        Path sourcePath = repoTool(source);
        assertThat(packagedPath).exists();
        assertThat(sourcePath).exists();
        assertThat(packagedPath).hasSameTextualContentAs(sourcePath);
    }

    static boolean toolsDirectoryExists() {
        return Files.isDirectory(repoTool("vane-mcp"));
    }
}
