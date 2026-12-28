package io.github.dogbone0714.slides;

import java.net.URI;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** /slides.json 的內容：給程式讀的公開簡報清單，網址一律是完整網址。 */
final class SlidesJson {

    private SlidesJson() {
    }

    static Map<String, Object> of(List<Slide> slides, URI site, LocalDate today) {
        var root = new LinkedHashMap<String, Object>();
        root.put("url", site.resolve("/slides").toString());
        root.put("total", slides.size());
        root.put("slides", slides.stream().map(s -> slide(SlideView.of(s, today), site)).toList());
        return root;
    }

    private static Map<String, Object> slide(Map<String, Object> view, URI site) {
        var json = new LinkedHashMap<String, Object>();
        json.put("title", view.get("title"));
        json.put("url", site.resolve("/slides/" + view.get("slug")).toString());
        copy(json, view, "summary", "language", "topics", "firstPresented", "latestPresented");
        copyUrls(json, view, site, "deckUrl", "cover");
        json.put("talks", ((List<?>) view.get("talks")).stream().map(item -> {
            @SuppressWarnings("unchecked") var talk = (Map<String, Object>) item;
            var out = new LinkedHashMap<String, Object>();
            copy(out, talk, "date", "event", "organizer", "topic");
            copyUrls(out, talk, site, "eventUrl", "videoUrl");
            out.put("photos", ((List<?>) talk.get("photos")).stream()
                .map(photo -> absolute((String) photo, site)).toList());
            return out;
        }).toList());
        return json;
    }

    private static void copy(Map<String, Object> to, Map<String, Object> from, String... keys) {
        for (var key : keys) {
            if (from.get(key) != null) {
                to.put(key, from.get(key));
            }
        }
    }

    private static void copyUrls(Map<String, Object> to, Map<String, Object> from, URI site,
        String... keys) {
        for (var key : keys) {
            if (from.get(key) instanceof String url) {
                to.put(key, absolute(url, site));
            }
        }
    }

    /** 站內路徑可能含未編碼的中文檔名，所以用字串相接而不是 URI 解析。 */
    private static String absolute(String url, URI site) {
        return url.startsWith("/") ? site.getScheme() + "://" + site.getAuthority() + url : url;
    }
}
