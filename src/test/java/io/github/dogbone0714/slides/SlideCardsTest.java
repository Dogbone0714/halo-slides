package io.github.dogbone0714.slides;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SlideCardsTest {

    private static final URI SITE = URI.create("https://blog.example.com/");

    private static String replace(String html) {
        return SlideCards.replace(html, SITE, Map.of("a-b", "[CARD$1]"), "/s.css");
    }

    @Test
    void replacesStandaloneLinks() {
        for (var html : new String[] {
            "<p>/slides/a-b</p>",
            "<p>https://blog.example.com/slides/a-b/</p>",
            "<p style=\"\"><a target=\"_blank\" href=\"https://blog.example.com/slides/a-b\">"
                + "<span>看<b>簡報</b></span></a> </p>"}) {
            assertEquals(Set.of("a-b"), SlideCards.findSlugs(html, SITE), html);
            assertTrue(replace("<h2>x</h2>" + html + "<p>y</p>")
                .endsWith("<h2>x</h2>[CARD$1]<p>y</p>"), html);
        }
    }

    @Test
    void leavesOtherContentAlone() {
        for (var html : new String[] {
            "<p>請看 <a href=\"/slides/a-b\">簡報</a></p>",
            "<p><a href=\"/slides/a-b\">一</a><a href=\"/slides/a-b\">二</a></p>",
            "<p>https://other.example.com/slides/a-b</p>",
            "<pre>/slides/a-b</pre>",
            "<p>/slides/a-b/open</p>"}) {
            assertTrue(SlideCards.findSlugs(html, SITE).isEmpty(), html);
            assertTrue(replace(html).endsWith(html), html);
        }
        assertTrue(replace("<p>/slides/unknown</p>").endsWith("<p>/slides/unknown</p>"));
    }

    @Test
    void escapesCardContent() {
        var view = new HashMap<String, Object>();
        view.put("slug", "a-b");
        view.put("title", "<script>x</script>");
        view.put("cover", "/a');x\"<.png");
        var html = SlideCards.render(view);
        assertFalse(html.contains("<script>"));
        assertTrue(html.contains("url('/a%27%29;x%22&lt;.png')"), html);
    }
}
