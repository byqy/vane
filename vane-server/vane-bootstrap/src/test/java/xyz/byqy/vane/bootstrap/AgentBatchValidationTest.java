package xyz.byqy.vane.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import xyz.byqy.vane.api.agent.AgentBatchController;

class AgentBatchValidationTest {

    @Test
    void rejectsPathTraversalAndBlockedPrefixes() {
        assertThat(AgentBatchController.validate(
                new AgentBatchController.BatchRequest.Item("1", "POST", "/api/v1/x/../agent/batch", null, null)))
                .isNotNull();
        assertThat(AgentBatchController.validate(
                new AgentBatchController.BatchRequest.Item("2", "POST", "/api/v1/x/%2e%2e/auth/login", null, null)))
                .isNotNull();
        assertThat(AgentBatchController.validate(
                new AgentBatchController.BatchRequest.Item("3", "POST", "/api/v1/auth/refresh", null, null)))
                .isNotNull();
        assertThat(AgentBatchController.validate(
                new AgentBatchController.BatchRequest.Item("4", "GET", "/api/v1/admin/users", null, null)))
                .isNotNull();
    }

    @Test
    void acceptsNormalizedAdminWritePath() {
        assertThat(AgentBatchController.validate(
                new AgentBatchController.BatchRequest.Item("1", "POST", "/api/v1/admin/notices", null, null)))
                .isNull();
    }
}
