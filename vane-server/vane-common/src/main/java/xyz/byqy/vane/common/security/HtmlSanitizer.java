package xyz.byqy.vane.common.security;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 零依赖 HTML 富文本白名单净化器（06 §5）：
 * <ul>
 *   <li>移除 script/style/iframe/object/embed/svg/math/form 等危险标签及其内容</li>
 *   <li>仅保留白名单排版标签与属性，剥离所有事件处理器（on*）与内联样式</li>
 *   <li>仅允许安全 URL 协议（http/https/mailto/tel/相对路径/锚点）</li>
 * </ul>
 */
public final class HtmlSanitizer {

    private static final Set<String> DROP_CONTENT_TAGS = Set.of(
            "script", "style", "iframe", "object", "embed", "svg", "math", "form",
            "noscript", "template", "applet", "textarea", "select", "option", "title"
    );

    private static final Set<String> ALLOWED_TAGS = Set.of(
            "p", "br", "hr", "strong", "b", "em", "i", "u", "s", "del", "ins",
            "sub", "sup", "h1", "h2", "h3", "h4", "h5", "h6",
            "ul", "ol", "li", "blockquote", "pre", "code", "span", "div",
            "figure", "figcaption", "table", "thead", "tbody", "tfoot", "tr", "th", "td",
            "a", "img"
    );

    private static final Set<String> VOID_TAGS = Set.of("br", "hr", "img");

    private static final Map<String, Set<String>> ALLOWED_ATTRS = Map.of(
            "a", Set.of("href", "title", "target", "rel"),
            "img", Set.of("src", "alt", "title", "width", "height"),
            "th", Set.of("colspan", "rowspan"),
            "td", Set.of("colspan", "rowspan"),
            "code", Set.of("class")
    );

    private static final Pattern TAG_PATTERN = Pattern.compile("<!--.*?-->|<(/?)([a-zA-Z][a-zA-Z0-9:-]*)([^>]*?)(/?)>",
            Pattern.DOTALL);
    private static final Pattern ATTR_PATTERN = Pattern.compile(
            "([a-zA-Z_:][a-zA-Z0-9_.:-]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'=<>`]+))");
    private static final Pattern SAFE_URL_PATTERN = Pattern.compile("^(https?:|mailto:|tel:|/(?!/)|#)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\u0000-\\u0020\\u007F]+");
    private static final Pattern NUMERIC_ENTITY_HEX = Pattern.compile("&#[xX]([0-9a-fA-F]+);?");
    private static final Pattern NUMERIC_ENTITY_DEC = Pattern.compile("&#([0-9]+);?");
    private static final Pattern SAFE_CLASS = Pattern.compile("^(?:language-[a-zA-Z0-9_+-]+\\s*)+$");

    private HtmlSanitizer() {
    }

    public static String sanitize(String html) {
        if (html == null || html.isEmpty()) {
            return html;
        }
        StringBuilder out = new StringBuilder(html.length());
        Matcher matcher = TAG_PATTERN.matcher(html);
        int cursor = 0;
        String dropUntilTag = null;
        int dropDepth = 0;

        while (matcher.find()) {
            int start = matcher.start();
            if (dropUntilTag == null && start > cursor) {
                out.append(escapeText(html.substring(cursor, start)));
            }
            cursor = matcher.end();

            String token = matcher.group(0);
            if (token.startsWith("<!--")) {
                continue;
            }
            boolean closing = "/".equals(matcher.group(1));
            String tag = matcher.group(2).toLowerCase(Locale.ROOT);
            String rawAttrs = matcher.group(3);
            boolean selfClosing = "/".equals(matcher.group(4));

            if (dropUntilTag != null) {
                if (tag.equals(dropUntilTag)) {
                    if (closing) {
                        dropDepth--;
                        if (dropDepth <= 0) {
                            dropUntilTag = null;
                            dropDepth = 0;
                        }
                    } else if (!selfClosing) {
                        dropDepth++;
                    }
                }
                continue;
            }

            if (DROP_CONTENT_TAGS.contains(tag)) {
                if (!closing && !selfClosing) {
                    dropUntilTag = tag;
                    dropDepth = 1;
                }
                continue;
            }

            if (!ALLOWED_TAGS.contains(tag)) {
                continue;
            }

            if (closing) {
                if (!VOID_TAGS.contains(tag)) {
                    out.append("</").append(tag).append('>');
                }
                continue;
            }

            out.append('<').append(tag);
            Set<String> allowedAttrs = ALLOWED_ATTRS.get(tag);
            boolean blankTarget = false;
            boolean hasRel = false;
            if (allowedAttrs != null && rawAttrs != null && !rawAttrs.isBlank()) {
                Matcher attrMatcher = ATTR_PATTERN.matcher(rawAttrs);
                while (attrMatcher.find()) {
                    String name = attrMatcher.group(1).toLowerCase(Locale.ROOT);
                    if (!allowedAttrs.contains(name)) {
                        continue;
                    }
                    String value = attrMatcher.group(2) != null ? attrMatcher.group(2)
                            : attrMatcher.group(3) != null ? attrMatcher.group(3)
                            : attrMatcher.group(4);
                    if (value == null) {
                        continue;
                    }
                    if ("href".equals(name) || "src".equals(name)) {
                        String safeUrl = sanitizeUrl(value);
                        if (safeUrl == null) {
                            continue;
                        }
                        out.append(' ').append(name).append("=\"").append(escapeAttr(safeUrl)).append('"');
                    } else if ("target".equals(name)) {
                        if ("_blank".equalsIgnoreCase(value.trim())) {
                            blankTarget = true;
                            out.append(" target=\"_blank\"");
                        }
                    } else if ("rel".equals(name)) {
                        hasRel = true;
                        out.append(" rel=\"noopener noreferrer\"");
                    } else if ("class".equals(name)) {
                        if (SAFE_CLASS.matcher(value.trim()).matches()) {
                            out.append(" class=\"").append(escapeAttr(value.trim())).append('"');
                        }
                    } else if ("width".equals(name) || "height".equals(name)
                            || "colspan".equals(name) || "rowspan".equals(name)) {
                        String trimmed = value.trim();
                        if (trimmed.matches("\\d{1,5}")) {
                            out.append(' ').append(name).append("=\"").append(trimmed).append('"');
                        }
                    } else {
                        out.append(' ').append(name).append("=\"").append(escapeAttr(value)).append('"');
                    }
                }
            }
            if ("a".equals(tag) && blankTarget && !hasRel) {
                out.append(" rel=\"noopener noreferrer\"");
            }
            if (VOID_TAGS.contains(tag)) {
                out.append(" />");
            } else {
                out.append('>');
            }
        }

        if (dropUntilTag == null && cursor < html.length()) {
            out.append(escapeText(html.substring(cursor)));
        }
        return out.toString();
    }

    public static String sanitizeUrl(String rawUrl) {
        if (rawUrl == null) {
            return null;
        }
        String decoded = decodeEntities(rawUrl);
        String compact = CONTROL_CHARS.matcher(decoded).replaceAll("").trim();
        if (compact.isEmpty()) {
            return null;
        }
        return SAFE_URL_PATTERN.matcher(compact).find() ? compact : null;
    }

    private static String decodeEntities(String input) {
        String s = input
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&colon;", ":")
                .replace("&tab;", "")
                .replace("&newline;", "");
        Matcher hex = NUMERIC_ENTITY_HEX.matcher(s);
        StringBuilder hexBuf = new StringBuilder();
        while (hex.find()) {
            try {
                int cp = Integer.parseInt(hex.group(1), 16);
                hex.appendReplacement(hexBuf, Matcher.quoteReplacement(new String(Character.toChars(cp))));
            } catch (IllegalArgumentException ignored) {
                hex.appendReplacement(hexBuf, "");
            }
        }
        hex.appendTail(hexBuf);
        Matcher dec = NUMERIC_ENTITY_DEC.matcher(hexBuf.toString());
        StringBuilder decBuf = new StringBuilder();
        while (dec.find()) {
            try {
                int cp = Integer.parseInt(dec.group(1), 10);
                dec.appendReplacement(decBuf, Matcher.quoteReplacement(new String(Character.toChars(cp))));
            } catch (IllegalArgumentException ignored) {
                dec.appendReplacement(decBuf, "");
            }
        }
        dec.appendTail(decBuf);
        return decBuf.toString();
    }

    private static String escapeText(String text) {
        return text.replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String escapeAttr(String value) {
        return value
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
