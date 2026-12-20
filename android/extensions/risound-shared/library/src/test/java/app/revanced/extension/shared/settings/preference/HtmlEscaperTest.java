package app.revanced.extension.shared.settings.preference;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HtmlEscaperTest {

    @Test
    public void escapeNeutralizesMarkupAndAttributeBreakout() {
        assertEquals("&lt;script&gt;alert(&quot;x&quot;)&lt;/script&gt;",
                HtmlEscaper.escape("<script>alert(\"x\")</script>"));
        assertEquals("&quot;&gt;&lt;img src=x&gt;",
                HtmlEscaper.escape("\"><img src=x>"));
        assertEquals("&amp;lt;", HtmlEscaper.escape("&lt;"));
        assertEquals("a&#39;b", HtmlEscaper.escape("a'b"));
        assertEquals("", HtmlEscaper.escape(null));
        assertEquals("", HtmlEscaper.escape(""));
    }

    @Test
    public void safeHttpUrlOnlyAllowsHttpAndHttps() {
        assertEquals("https://revanced.app", HtmlEscaper.safeHttpUrl("https://revanced.app"));
        assertEquals("http://example.com/x?a=b", HtmlEscaper.safeHttpUrl(" http://example.com/x?a=b "));
        assertEquals("HTTPS://revanced.app", HtmlEscaper.safeHttpUrl("HTTPS://revanced.app"));

        assertEquals("", HtmlEscaper.safeHttpUrl("javascript:alert(1)"));
        assertEquals("", HtmlEscaper.safeHttpUrl("JaVaScRiPt:alert(1)"));
        assertEquals("", HtmlEscaper.safeHttpUrl("data:text/html,<script>alert(1)</script>"));
        assertEquals("", HtmlEscaper.safeHttpUrl("file:///etc/passwd"));
        assertEquals("", HtmlEscaper.safeHttpUrl("revanced.app"));
        assertEquals("", HtmlEscaper.safeHttpUrl(null));
    }
}
