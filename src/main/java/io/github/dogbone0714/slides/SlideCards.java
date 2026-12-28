package io.github.dogbone0714.slides;

import java.net.URI;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.util.HtmlUtils;

/**
 * 把文章中「獨立一段、只有簡報網址」的內容換成簡報卡片。
 * 網址夾在句子裡時維持原樣。
 */
final class SlideCards {

    private static final String URL =
        "((?:https?://[^\\s\"'<>/]+)?)/slides/([a-z0-9]+(?:-[a-z0-9]+)*)/?";

    private static final Pattern PARAGRAPH = Pattern.compile(
        "<p(?:\\s[^>]*)?>\\s*(?:"
            + "<a\\s[^>]*?href=\"" + URL + "\"[^>]*>(?:(?!</a>|</p>).)*+</a>"
            + "|" + URL
            + ")\\s*</p>", Pattern.DOTALL);

    private SlideCards() {
    }

    static Set<String> findSlugs(String html, URI site) {
        var slugs = new LinkedHashSet<String>();
        if (html == null || !html.contains("/slides/")) {
            return slugs;
        }
        var matcher = PARAGRAPH.matcher(html);
        while (matcher.find()) {
            if (isThisSite(origin(matcher), site)) {
                slugs.add(slug(matcher));
            }
        }
        return slugs;
    }

    /** cards 的 key 是代稱；找不到的簡報保留原本的連結。 */
    static String replace(String html, URI site, Map<String, String> cards, String stylesheet) {
        if (cards.isEmpty()) {
            return html;
        }
        var replaced = PARAGRAPH.matcher(html).replaceAll(match -> {
            var card = isThisSite(origin(match), site) ? cards.get(slug(match)) : null;
            return Matcher.quoteReplacement(card == null ? match.group() : card);
        });
        return "<link rel=\"stylesheet\" href=\"" + HtmlUtils.htmlEscape(stylesheet) + "\">"
            + replaced;
    }

    static String render(Map<String, Object> view) {
        var html = new StringBuilder("<a class=\"hs-card\" href=\"/slides/")
            .append(view.get("slug")).append("\">");
        if (view.get("cover") instanceof String cover) {
            // 用背景圖而不是 img，避免主題的圖片燈箱把卡片連結搶走
            html.append("<span class=\"hs-card-cover\" style=\"background-image:url('")
                .append(HtmlUtils.htmlEscape(cssUrl(cover))).append("')\"></span>");
        }
        html.append("<span class=\"hs-card-body\"><span class=\"hs-card-title\">")
            .append(HtmlUtils.htmlEscape((String) view.get("title"))).append("</span>");
        if (view.get("summary") instanceof String summary) {
            html.append("<span class=\"hs-card-summary\">")
                .append(HtmlUtils.htmlEscape(summary)).append("</span>");
        }
        html.append("<span class=\"hs-card-meta\">簡報");
        if (view.get("latestPresented") != null) {
            html.append("　").append(view.get("latestPresented"));
        }
        return html.append("</span></span></a>").toString();
    }

    private static String cssUrl(String url) {
        return url.replace("\\", "%5C").replace("'", "%27").replace("\"", "%22")
            .replace("(", "%28").replace(")", "%29").replace("\n", "").replace("\r", "");
    }

    private static String origin(MatchResult matcher) {
        return matcher.group(2) != null ? matcher.group(1) : matcher.group(3);
    }

    private static String slug(MatchResult matcher) {
        return matcher.group(2) != null ? matcher.group(2) : matcher.group(4);
    }

    private static boolean isThisSite(String origin, URI site) {
        if (origin == null || origin.isEmpty()) {
            return true;
        }
        try {
            return site != null && URI.create(origin).getAuthority()
                .equalsIgnoreCase(site.getAuthority());
        } catch (IllegalArgumentException | NullPointerException e) {
            return false;
        }
    }
}
