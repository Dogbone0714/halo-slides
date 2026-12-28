package io.github.dogbone0714.slides;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/** 判斷一份簡報能不能直接在頁面上預覽，以及該用哪個網址。 */
public record DeckEmbed(Kind kind, String url) {

    public enum Kind { PDF, FRAME }

    private static final Pattern GOOGLE_SLIDES = Pattern.compile(
        "^https://docs\\.google\\.com/presentation/(?:u/\\d+/)?d/((?:e/)?[\\w-]+)(?:[/?#].*)?$");
    private static final Pattern CANVA = Pattern.compile(
        "^https://www\\.canva\\.com/design/([\\w-]+(?:/[\\w-]+)?)/(?:view|watch)(?:[/?#].*)?$");

    /** 無法預覽時回傳 null，頁面只顯示「開啟簡報」按鈕。 */
    public static DeckEmbed of(String deckUrl, String embedUrl) {
        var custom = safeUrl(embedUrl);
        if (custom != null) {
            return new DeckEmbed(isPdf(custom) ? Kind.PDF : Kind.FRAME, custom);
        }
        var deck = safeUrl(deckUrl);
        if (deck == null) {
            return null;
        }
        if (isPdf(deck)) {
            return new DeckEmbed(Kind.PDF, deck);
        }
        var google = GOOGLE_SLIDES.matcher(deck);
        if (google.matches()) {
            return new DeckEmbed(Kind.FRAME,
                "https://docs.google.com/presentation/d/" + google.group(1) + "/embed");
        }
        var canva = CANVA.matcher(deck);
        if (canva.matches()) {
            return new DeckEmbed(Kind.FRAME,
                "https://www.canva.com/design/" + canva.group(1) + "/view?embed");
        }
        return null;
    }

    /** 只接受 http(s) 或站內路徑，擋掉 javascript: 之類的網址；不合格回傳 null。 */
    public static String safeUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        var value = url.strip();
        var lower = value.toLowerCase(Locale.ROOT);
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            return value;
        }
        return value.startsWith("/") && !value.startsWith("//") && !value.startsWith("/\\")
            ? value : null;
    }

    private static boolean isPdf(String url) {
        // 檔名可能含未編碼的中文或空白，URI 解析失敗時改用字串處理
        String path;
        try {
            path = URI.create(url).getPath();
        } catch (IllegalArgumentException e) {
            path = url.split("[?#]", 2)[0];
        }
        return path != null && path.toLowerCase(Locale.ROOT).endsWith(".pdf");
    }
}
