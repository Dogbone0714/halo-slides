package io.github.dogbone0714.slides;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import run.halo.app.extension.Metadata;

class SlideViewTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);

    private static Slide slide(String name, String created, String... dates) {
        var slide = new Slide();
        var metadata = new Metadata();
        metadata.setName(name);
        metadata.setCreationTimestamp(Instant.parse(created + "T00:00:00Z"));
        slide.setMetadata(metadata);
        slide.getSpec().setTitle(name);
        slide.getSpec().setSlug(name);
        slide.getSpec().setPublished(true);
        slide.getSpec().setTalks(Stream.of(dates).map(date -> {
            var talk = new Slide.Talk();
            talk.setDate(date);
            talk.setEvent("e");
            return talk;
        }).toList());
        return slide;
    }

    @Test
    void datesComeFromPastTalksOnly() {
        var view = SlideView.of(
            slide("a", "2026-01-01", "2026-12-11", "2027-03-01", "2026-12-09"), TODAY);
        assertEquals("2026-12-09", view.get("firstPresented"));
        assertEquals("2026-12-11", view.get("latestPresented"));
        assertEquals(2, view.get("presentedCount"));
        assertEquals(3, ((List<?>) view.get("talks")).size());
        assertNull(SlideView.of(slide("b", "2026-01-01"), TODAY).get("latestPresented"));
    }

    @Test
    void sortsByLatestTalkThenCreation() {
        var sorted = SlideView.sort(List.of(
            slide("old", "2026-12-01", "2025-01-01"),
            slide("untold", "2026-06-01"),
            slide("recent", "2024-01-01", "2024-02-01", "2026-12-01")), TODAY);
        assertEquals(List.of("recent", "untold", "old"),
            sorted.stream().map(s -> s.getMetadata().getName()).toList());
    }

    @Test
    void draftsAndDeletedAreNotPublic() {
        var draft = slide("a", "2026-01-01");
        draft.getSpec().setPublished(false);
        assertFalse(SlideView.isPublic(draft));
        var deleted = slide("b", "2026-01-01");
        deleted.getMetadata().setDeletionTimestamp(Instant.now());
        assertFalse(SlideView.isPublic(deleted));
    }

    @Test
    void pastTalksAcrossSlides() {
        var a = slide("a", "2026-01-01", "2026-12-11", "2027-03-01");
        a.getSpec().getTalks().getFirst().setOrganizer("甲單位");
        var b = slide("b", "2026-01-01", "2026-12-20", "2025-01-01");
        b.getSpec().getTalks().forEach(talk -> talk.setOrganizer("乙單位"));
        b.getSpec().getTalks().getFirst().setTopic("自訂主題");
        b.getSpec().getTalks().getFirst().setPhotos(List.of("/upload/1.jpg", "javascript:x"));

        var talks = SlideView.pastTalks(List.of(a, b), TODAY);
        assertEquals(List.of("2026-12-20", "2026-12-11", "2025-01-01"),
            talks.stream().map(t -> t.get("date")).toList());
        assertEquals("自訂主題", talks.getFirst().get("topic"));
        assertEquals("b", talks.getLast().get("topic"));
        assertEquals(List.of("/upload/1.jpg"), talks.getFirst().get("photos"));
        assertEquals(List.of("乙單位", "甲單位"), SlideView.organizers(talks));
    }

    @Test
    void countsTopics() {
        var a = slide("a", "2026-01-01");
        a.getSpec().setTopics(List.of("創業", "開源", "開源"));
        var b = slide("b", "2026-01-01");
        b.getSpec().setTopics(List.of("開源"));
        var counts = SlideView.topicCounts(List.of(a, b));
        assertEquals("開源", counts.getFirst().get("name"));
        assertEquals(2, counts.getFirst().get("count"));
    }
}
