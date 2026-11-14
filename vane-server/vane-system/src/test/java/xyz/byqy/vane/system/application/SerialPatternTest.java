package xyz.byqy.vane.system.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import xyz.byqy.vane.common.error.ApiException;

/** 编号模板解析与渲染（ADM-07 / ADR-033）。 */
class SerialPatternTest {

    private static final LocalDate DATE = LocalDate.of(2026, 11, 14);

    @Test
    void rendersPrefixDateAndPaddedSequence() {
        assertThat(SerialPattern.parse("PG{YYYY}{MM}{seq:4}").render(DATE, 7))
                .isEqualTo("PG2026110007");
        assertThat(SerialPattern.parse("X-{YY}{DD}{seq:3}").render(DATE, 42))
                .isEqualTo("X-2614042");
    }

    @Test
    void sequenceBeyondWidthIsNotTruncated() {
        assertThat(SerialPattern.parse("N{seq:3}").render(DATE, 12_345))
                .isEqualTo("N12345");
    }

    @Test
    void checkDigitSatisfiesLuhn() {
        String value = SerialPattern.parse("{YYYY}{MM}{DD}{seq:6}{check}").render(DATE, 123);
        assertThat(value).matches("\\d{15}");
        assertThat(luhnValid(value)).isTrue();
        // 改动任意一位数字后校验失败
        char flipped = value.charAt(3) == '9' ? '0' : (char) (value.charAt(3) + 1);
        assertThat(luhnValid(value.substring(0, 3) + flipped + value.substring(4))).isFalse();
    }

    @Test
    void rejectsMalformedPatterns() {
        for (String pattern : new String[] {
                "PG{YYYY}",                       // 缺 seq
                "PG{seq:4}{seq:4}",               // 多个 seq
                "PG{seq:13}",                     // 宽度越界
                "PG{seq:0}",                      // 宽度非法
                "PG{foo}{seq:4}",                 // 未知占位符
                "PG {seq:4}",                     // 字面量含空格
                "{check}{seq:4}",                 // 校验位在序列之前
                "PG{seq:4}{check}{check}",        // 多个校验位
                "PG{YYYY"                         // 未闭合
        }) {
            assertThatThrownBy(() -> SerialPattern.parse(pattern), pattern)
                    .isInstanceOf(ApiException.class)
                    .satisfies(error -> assertThat(((ApiException) error).errorCode().code())
                            .isEqualTo("SERIAL.PATTERN.INVALID"));
        }
    }

    private static boolean luhnValid(String value) {
        int sum = 0;
        boolean doubleIt = false;
        for (int i = value.length() - 1; i >= 0; i--) {
            char c = value.charAt(i);
            if (c < '0' || c > '9') {
                continue;
            }
            int digit = c - '0';
            if (doubleIt) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleIt = !doubleIt;
        }
        return sum % 10 == 0;
    }
}
