package io.github.dogbone0714.slides;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import run.halo.app.extension.Metadata;

class SlidesJsonTest {

    @Test
    void usesAbsoluteUrls() {
        var slide = new Slide();
        slide.setMetadata(new Metadata());
        slide.getMetadata().setName("x");
        slide.getSpec().setTitle("標題");
        slide.getSpec().setSlug("a");
        slide.getSpec().setDeckUrl("/upload/中文.pdf");
        slide.getSpec().setCover("https://img.example.com/c.png");
        var json = SlidesJson.of(List.of(slide), URI.create("https://blog.example.com/"),
            LocalDate.of(2026, 12, 29));
        var item = (Map<?, ?>) ((List<?>) json.get("slides")).getFirst();
        assertEquals("https://blog.example.com/slides/a", item.get("url"));
        assertEquals("https://blog.example.com/upload/中文.pdf", item.get("deckUrl"));
        assertEquals("https://img.example.com/c.png", item.get("cover"));
        assertFalse(item.containsKey("summary"));
    }

    @Test
    void encodesRedirectTarget() {
        assertEquals("/upload/%E4%B8%AD%20a%20b.pdf?x=1",
            SlidesPageRouter.encode("/upload/中 a%20b.pdf?x=1"));
    }
}
