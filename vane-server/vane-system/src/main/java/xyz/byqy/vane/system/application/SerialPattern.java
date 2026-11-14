package xyz.byqy.vane.system.application;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;

/**
 * 编号规则模板（ADM-07 / ADR-033）：把 {@code PG{YYYY}{MM}{seq:4}} 这类模板解析成段并渲染。
 *
 * <p>支持的占位符：{@code {YYYY}} / {@code {YY}} / {@code {MM}} / {@code {DD}} 日期段、
 * 恰好一个 {@code {seq:N}}（N 为 1–12 的补零宽度）、最多一个 {@code {check}}（Luhn 校验位，
 * 必须位于序列段之后）。其余部分为字面量，只允许字母、数字与 {@code . _ - /}。</p>
 *
 * <p>校验位对**此前已渲染内容中的数字**按标准 Luhn 计算：校验位本身位于最右，
 * 从它左边第一位开始交替乘 2（超过 9 减 9），取使整体数字和能被 10 整除的那一位。
 * 这样外部系统无需查询序列即可复核编号是否被抄错。</p>
 */
public final class SerialPattern {

    private static final int MAX_LENGTH = 128;
    private static final Pattern TOKEN = Pattern.compile("\\{([^{}]+)\\}");
    private static final Pattern LITERAL = Pattern.compile("[A-Za-z0-9._\\-/]+");

    private final String source;
    private final List<Segment> segments;

    private SerialPattern(String source, List<Segment> segments) {
        this.source = source;
        this.segments = segments;
    }

    private interface Segment {
        void append(StringBuilder out, LocalDate date, long sequence);
    }

    private record Literal(String text) implements Segment {
        @Override
        public void append(StringBuilder out, LocalDate date, long sequence) {
            out.append(text);
        }
    }

    private record DatePart(String part) implements Segment {
        @Override
        public void append(StringBuilder out, LocalDate date, long sequence) {
            switch (part) {
                case "YYYY" -> out.append(String.format("%04d", date.getYear()));
                case "YY" -> out.append(String.format("%02d", date.getYear() % 100));
                case "MM" -> out.append(String.format("%02d", date.getMonthValue()));
                case "DD" -> out.append(String.format("%02d", date.getDayOfMonth()));
                default -> throw new IllegalStateException("unsupported date part: " + part);
            }
        }
    }

    private record Sequence(int width) implements Segment {
        @Override
        public void append(StringBuilder out, LocalDate date, long sequence) {
            String value = Long.toString(sequence);
            if (value.length() < width) {
                out.append("0".repeat(width - value.length()));
            }
            out.append(value);
        }
    }

    private enum CheckDigit implements Segment {
        INSTANCE;

        @Override
        public void append(StringBuilder out, LocalDate date, long sequence) {
            out.append(luhn(out));
        }
    }

    /** 解析模板；非法模板抛 {@code 422 SERIAL.PATTERN.INVALID}。 */
    public static SerialPattern parse(String pattern) {
        if (pattern == null || pattern.isBlank() || pattern.length() > MAX_LENGTH) {
            throw invalid();
        }
        List<Segment> segments = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(pattern);
        int cursor = 0;
        int seqCount = 0;
        int checkCount = 0;
        while (matcher.find()) {
            addLiteral(segments, pattern.substring(cursor, matcher.start()));
            String token = matcher.group(1);
            switch (token) {
                case "YYYY", "YY", "MM", "DD" -> segments.add(new DatePart(token));
                case "check" -> {
                    if (checkCount++ > 0 || seqCount == 0) {
                        throw invalid();
                    }
                    segments.add(CheckDigit.INSTANCE);
                }
                default -> {
                    if (!token.startsWith("seq:") || !token.substring(4).matches("[1-9]|1[0-2]")) {
                        throw invalid();
                    }
                    if (seqCount++ > 0) {
                        throw invalid();
                    }
                    segments.add(new Sequence(Integer.parseInt(token.substring(4))));
                }
            }
            cursor = matcher.end();
        }
        addLiteral(segments, pattern.substring(cursor));
        if (seqCount != 1) {
            throw invalid();
        }
        return new SerialPattern(pattern, List.copyOf(segments));
    }

    private static void addLiteral(List<Segment> segments, String text) {
        if (text.isEmpty()) {
            return;
        }
        if (!LITERAL.matcher(text).matches()) {
            throw invalid();
        }
        segments.add(new Literal(text));
    }

    private static ApiException invalid() {
        return new ApiException(CommonErrors.SERIAL_PATTERN_INVALID);
    }

    /** 按给定日期与序列值渲染；序列超出宽度时不截断，避免编号回绕。 */
    public String render(LocalDate date, long sequence) {
        StringBuilder out = new StringBuilder();
        for (Segment segment : segments) {
            segment.append(out, date, sequence);
        }
        return out.toString();
    }

    private static char luhn(CharSequence rendered) {
        int sum = 0;
        boolean doubleIt = true;
        for (int i = rendered.length() - 1; i >= 0; i--) {
            char c = rendered.charAt(i);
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
        return (char) ('0' + (10 - sum % 10) % 10);
    }

    public String source() {
        return source;
    }
}
