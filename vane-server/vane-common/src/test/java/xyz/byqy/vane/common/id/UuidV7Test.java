package xyz.byqy.vane.common.id;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class UuidV7Test {

    @Test
    void generatesVersion7Variant2AndMonotonicOrder() {
        UUID prev = UuidV7.next();
        assertThat(prev.version()).isEqualTo(7);
        assertThat(prev.variant()).isEqualTo(2);

        for (int i = 0; i < 1000; i++) {
            UUID curr = UuidV7.next();
            assertThat(curr.version()).isEqualTo(7);
            assertThat(curr.variant()).isEqualTo(2);
            assertThat(curr.toString().compareTo(prev.toString())).isPositive();
            prev = curr;
        }
    }
}
