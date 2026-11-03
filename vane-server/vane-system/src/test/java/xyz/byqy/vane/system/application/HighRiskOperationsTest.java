package xyz.byqy.vane.system.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 高危写操作的判定口径：删除全部覆盖，其余按「提权 / 不可逆」逐条登记。 */
class HighRiskOperationsTest {

    @Test
    void everyDeleteIsHighRisk() {
        assertThat(HighRiskOperations.covers("DELETE", "/api/v1/admin/tags/6f1f0f4c-0000-0000-0000-000000000000")).isTrue();
        assertThat(HighRiskOperations.covers("DELETE", "/api/v1/admin/tags/{id}")).isTrue();
        assertThat(HighRiskOperations.covers("DELETE", "/api/v1/content/articles/abc")).isTrue();
        assertThat(HighRiskOperations.covers("delete", "/api/v1/admin/users/abc")).isTrue();
    }

    @Test
    void confirmationEndpointIsNotLockedByItself() {
        assertThat(HighRiskOperations.covers("DELETE", "/api/v1/agent/confirmations")).isFalse();
        assertThat(HighRiskOperations.covers("DELETE", "/api/v1/agent")).isFalse();
    }

    @Test
    void privilegeChangesAreHighRisk() {
        assertThat(HighRiskOperations.covers("PUT", "/api/v1/admin/roles/abc/permissions")).isTrue();
        assertThat(HighRiskOperations.covers("PUT", "/api/v1/admin/roles/{id}/permissions")).isTrue();
        assertThat(HighRiskOperations.covers("PUT", "/api/v1/admin/roles/abc/depts")).isTrue();
        assertThat(HighRiskOperations.covers("PUT", "/api/v1/admin/users/abc/roles")).isTrue();
    }

    @Test
    void credentialAndMfaOperationsAreHighRisk() {
        assertThat(HighRiskOperations.covers("POST", "/api/v1/admin/users/abc/reset-password")).isTrue();
        assertThat(HighRiskOperations.covers("POST", "/api/v1/admin/users/{id}/reset-password")).isTrue();
        assertThat(HighRiskOperations.covers("POST", "/api/v1/auth/mfa/disable")).isTrue();
    }

    @Test
    void ordinaryWritesAreNotHighRisk() {
        assertThat(HighRiskOperations.covers("PUT", "/api/v1/admin/roles/abc")).isFalse();
        assertThat(HighRiskOperations.covers("PATCH", "/api/v1/admin/users/abc")).isFalse();
        assertThat(HighRiskOperations.covers("POST", "/api/v1/admin/users")).isFalse();
        assertThat(HighRiskOperations.covers("POST", "/api/v1/admin/tags")).isFalse();
        assertThat(HighRiskOperations.covers("POST", "/api/v1/auth/password")).isFalse();
        assertThat(HighRiskOperations.covers("POST", "/api/v1/auth/mfa/bind")).isFalse();
        assertThat(HighRiskOperations.covers("GET", "/api/v1/admin/roles")).isFalse();
    }

    @Test
    void pathMustMatchTheWholeSegment() {
        assertThat(HighRiskOperations.covers("POST", "/api/v1/admin/users/abc/reset-password/extra")).isFalse();
        assertThat(HighRiskOperations.covers("PUT", "/api/v1/admin/roles/abc/permissions/extra")).isFalse();
        assertThat(HighRiskOperations.covers("POST", "/api/v1/auth/mfa/disable-all")).isFalse();
        // reset-password 不属于 DELETE 规则，POST 之外的动词不被覆盖
        assertThat(HighRiskOperations.covers("PUT", "/api/v1/admin/users/abc/reset-password")).isFalse();
    }

    @Test
    void blankInputsAreNotHighRisk() {
        assertThat(HighRiskOperations.covers(null, "/api/v1/admin/tags/abc")).isFalse();
        assertThat(HighRiskOperations.covers("DELETE", null)).isFalse();
        assertThat(HighRiskOperations.covers(" ", " ")).isFalse();
    }

    @Test
    void rulesAreDeclaredExplicitly() {
        assertThat(HighRiskOperations.rules()).hasSize(6);
        assertThat(HighRiskOperations.rules()).allSatisfy(rule -> {
            assertThat(rule.method()).isUpperCase();
            assertThat(rule.path().pattern()).startsWith("^/api/v1/");
        });
    }
}
