package io.github.dogbone0714.slides;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class DeckEmbedTest {

    @Test
    void pdfIncludingChineseFileNames() {
        assertEquals(DeckEmbed.Kind.PDF, DeckEmbed.of("/upload/a.PDF?x=1", null).kind());
        assertEquals(DeckEmbed.Kind.PDF,
            DeckEmbed.of("https://img.example.com/我的 簡報.pdf", null).kind());
    }

    @Test
    void googleSlides() {
        var expected = "https://docs.google.com/presentation/d/abc_-1/embed";
        assertEquals(expected, DeckEmbed.of(
            "https://docs.google.com/presentation/d/abc_-1/edit?usp=sharing", null).url());
        assertEquals("https://docs.google.com/presentation/d/e/2PACX-x/embed", DeckEmbed.of(
            "https://docs.google.com/presentation/d/e/2PACX-x/pub?start=false", null).url());
    }

    @Test
    void canvaOnlyPublicViewLinks() {
        assertEquals("https://www.canva.com/design/DAF1/tok-en/view?embed", DeckEmbed.of(
            "https://www.canva.com/design/DAF1/tok-en/view?utm_content=x", null).url());
        assertNull(DeckEmbed.of("https://www.canva.com/design/DAF1/tok/edit", null));
    }

    @Test
    void customEmbedWins() {
        assertEquals("https://slides.example.com/e",
            DeckEmbed.of("/a.pdf", "https://slides.example.com/e").url());
    }

    @Test
    void rejectsUnsafeUrls() {
        assertNull(DeckEmbed.safeUrl("javascript:alert(1)"));
        assertNull(DeckEmbed.safeUrl("//evil.example.com"));
        assertNull(DeckEmbed.safeUrl("data:text/html,x"));
        assertNull(DeckEmbed.safeUrl(" "));
        assertNull(DeckEmbed.of("https://example.com/deck", null));
    }
}
