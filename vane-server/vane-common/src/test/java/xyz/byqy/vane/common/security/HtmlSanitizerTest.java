package xyz.byqy.vane.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HtmlSanitizerTest {

    @Test
    void removesScriptAndEventHandlers() {
        String dirty = "<p onclick=\"alert(1)\">hello</p><script>alert(2)</script><img src=x onerror=alert(3)>";
        String clean = HtmlSanitizer.sanitize(dirty);

        assertThat(clean).doesNotContain("script", "onclick", "onerror", "alert(");
        assertThat(clean).contains("<p>hello</p>");
    }

    @Test
    void blocksDangerousUrlSchemes() {
        String dirty = "<a href=\"javascript:alert(1)\">bad</a>"
                + "<a href=\"&#106;avascript:alert(2)\">enc</a>"
                + "<a href=\"//evil.com\">proto</a>"
                + "<a href=\"https://example.com\" target=\"_blank\">good</a>";
        String clean = HtmlSanitizer.sanitize(dirty);

        assertThat(clean).doesNotContain("javascript:", "//evil.com");
        assertThat(clean).contains("<a href=\"https://example.com\" target=\"_blank\" rel=\"noopener noreferrer\">good</a>");
    }

    @Test
    void stripsSvgAndIframeContent() {
        String dirty = "<div>ok<svg><script>alert(1)</script></svg><iframe src=\"https://evil.com\">x</iframe></div>";
        assertThat(HtmlSanitizer.sanitize(dirty)).isEqualTo("<div>ok</div>");
    }

    @Test
    void preservesSafeFormatting() {
        String html = "<h2>Title</h2><p><strong>Bold</strong> and <em>italic</em></p><ul><li>One</li></ul>";
        assertThat(HtmlSanitizer.sanitize(html)).isEqualTo(html);
    }
}
