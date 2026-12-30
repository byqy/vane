package xyz.byqy.vane.system.infrastructure;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;

class OutboundHostGuardTest {

    private final OutboundHostGuard guard = new OutboundHostGuard(false);

    @Test
    void blocksLoopbackMetadataAndPrivateAddresses() {
        for (String host : new String[] { "127.0.0.1", "localhost", "169.254.169.254", "10.0.0.1",
                "172.16.0.10", "192.168.1.1", "0.0.0.0", "100.64.0.5", "fc00::1", "::1" }) {
            assertThatThrownBy(() -> guard.validateHost(host))
                    .as("should block %s", host)
                    .isInstanceOf(ApiException.class)
                    .extracting(ex -> ((ApiException) ex).errorCode())
                    .isEqualTo(CommonErrors.VALIDATION_INVALID);
        }
    }

    @Test
    void allowsPublicIpAndPrivateWhenConfigured() {
        assertThatCode(() -> guard.validateHost("93.184.216.34")).doesNotThrowAnyException();
        assertThatCode(() -> guard.validateEndpoint("https://93.184.216.34/api")).doesNotThrowAnyException();

        OutboundHostGuard permissive = new OutboundHostGuard(true);
        assertThatCode(() -> permissive.validateHost("127.0.0.1")).doesNotThrowAnyException();
    }

    @Test
    void rejectsHeaderInjectionChars() {
        assertThatThrownBy(() -> guard.validateHost("smtp.example.com\r\nBcc:evil"))
                .isInstanceOf(ApiException.class);
    }
}
