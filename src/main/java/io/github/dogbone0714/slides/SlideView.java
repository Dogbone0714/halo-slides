package io.github.dogbone0714.slides;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 把 Slide 轉成模板用的 Map。模板一律使用 Map，
 * 避免 SpEL 在外掛類別載入器下呼叫方法的問題。
 */
final class SlideView {

    private SlideView() {
    }

    static boolean isPublic(Slide slide) {
        return Boolean.TRUE.equals(slide.getSpec().getPublished())
            && slide.getMetadata().getDeletionTimestamp() == null;
    }

    /** 最近講過的在前；還沒講過的依建立日期排。 */
    static List<Slide> sort(Collection<Slide> slides, LocalDate today) {
        return slides.stream()
            .sorted(Comparator.comparing((Slide s) -> sortKey(s, today)).reversed()
                .thenComparing(s -> s.getMetadata().getName()))
            .toList();
    }

    private static String sortKey(Slide slide, LocalDate today) {
        var dates = pastDates(slide, today);
        if (!dates.isEmpty()) {
            return dates.getLast();
        }
        Instant created = slide.getMetadata().getCreationTimestamp();
        return created == null ? "" : created.toString().substring(0, 10);
    }

    static Map<String, Object> of(Slide slide, LocalDate today) {
        var spec = slide.getSpec();
        var dates = pastDates(slide, today);
        var talks = talks(slide);
        var embed = DeckEmbed.of(spec.getDeckUrl(), spec.getEmbedUrl());

        var view = new HashMap<String, Object>();
        view.put("name", slide.getMetadata().getName());
        view.put("title", spec.getTitle());
        view.put("slug", spec.getSlug());
        view.put("summary", blankToNull(spec.getSummary()));
        view.put("cover", DeckEmbed.safeUrl(spec.getCover()));
        view.put("deckUrl", DeckEmbed.safeUrl(spec.getDeckUrl()));
        view.put("embedKind", embed == null ? null : embed.kind().name());
        view.put("embedUrl", embed == null ? null : embed.url());
        view.put("language", blankToNull(spec.getLanguage()));
        view.put("topics", topics(slide));
        view.put("talks", talks);
        view.put("hasVideo", talks.stream().anyMatch(t -> t.get("videoUrl") != null));
        view.put("presentedCount", dates.size());
        view.put("firstPresented", dates.isEmpty() ? null : dates.getFirst());
        view.put("latestPresented", dates.isEmpty() ? null : dates.getLast());
        return view;
    }

    static List<String> topics(Slide slide) {
        var topics = slide.getSpec().getTopics();
        return topics == null ? List.of() : topics.stream()
            .filter(t -> t != null && !t.isBlank()).map(String::strip).distinct().toList();
    }

    /** 各主題的簡報數，數量多的在前。 */
    static List<Map<String, Object>> topicCounts(Collection<Slide> slides) {
        var counts = new LinkedHashMap<String, Integer>();
        slides.forEach(s -> topics(s).forEach(t -> counts.merge(t, 1, Integer::sum)));
        return counts.entrySet().stream()
            .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
            .map(e -> Map.<String, Object>of("name", e.getKey(), "count", e.getValue()))
            .toList();
    }

    /** 所有簡報已經講過的場次，新的在前，給演講實績頁使用。 */
    static List<Map<String, Object>> pastTalks(Collection<Slide> slides, LocalDate today) {
        var result = new ArrayList<Map<String, Object>>();
        for (var slide : slides) {
            for (var talk : talks(slide)) {
                if (isPast((String) talk.get("date"), today)) {
                    talk.putIfAbsent("topic", slide.getSpec().getTitle());
                    talk.put("slideSlug", slide.getSpec().getSlug());
                    result.add(talk);
                }
            }
        }
        result.sort(Comparator.comparing(
            (Map<String, Object> talk) -> (String) talk.get("date")).reversed());
        return result;
    }

    /** 合作過的主辦單位，不重複，最近合作的在前。 */
    static List<Object> organizers(List<Map<String, Object>> talks) {
        return talks.stream().map(talk -> talk.get("organizer"))
            .filter(Objects::nonNull).distinct().toList();
    }

    private static List<Map<String, Object>> talks(Slide slide) {
        var talks = slide.getSpec().getTalks();
        if (talks == null) {
            return List.of();
        }
        var result = new ArrayList<Map<String, Object>>();
        talks.stream()
            .sorted(Comparator.comparing(Slide.Talk::getDate,
                Comparator.nullsFirst(Comparator.<String>naturalOrder())).reversed())
            .forEach(talk -> {
                var view = new HashMap<String, Object>();
                view.put("date", talk.getDate());
                view.put("event", talk.getEvent());
                view.put("organizer", blankToNull(talk.getOrganizer()));
                view.put("topic", blankToNull(talk.getTopic()));
                view.put("photos", talk.getPhotos() == null ? List.of() : talk.getPhotos().stream()
                    .map(DeckEmbed::safeUrl).filter(Objects::nonNull).toList());
                view.put("eventUrl", DeckEmbed.safeUrl(talk.getEventUrl()));
                view.put("videoUrl", DeckEmbed.safeUrl(talk.getVideoUrl()));
                result.add(view);
            });
        return result;
    }

    /** 已經講過的日期（由舊到新），未來的場次不算「最近使用」。 */
    private static List<String> pastDates(Slide slide, LocalDate today) {
        var talks = slide.getSpec().getTalks();
        if (talks == null) {
            return List.of();
        }
        return talks.stream().map(Slide.Talk::getDate)
            .filter(date -> isPast(date, today)).sorted().toList();
    }

    private static boolean isPast(String date, LocalDate today) {
        try {
            return date != null && !LocalDate.parse(date).isAfter(today);
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
