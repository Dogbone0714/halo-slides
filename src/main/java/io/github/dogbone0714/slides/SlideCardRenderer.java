package io.github.dogbone0714.slides;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.infra.ExternalUrlSupplier;
import run.halo.app.plugin.PluginContext;

@Component
public class SlideCardRenderer {

    private static final Logger log = LoggerFactory.getLogger(SlideCardRenderer.class);

    private final SlideService slideService;
    private final ExternalUrlSupplier externalUrl;
    private final String stylesheet;

    public SlideCardRenderer(SlideService slideService, ExternalUrlSupplier externalUrl,
        PluginContext pluginContext) {
        this.slideService = slideService;
        this.externalUrl = externalUrl;
        this.stylesheet =
            "/plugins/halo-slides/assets/static/slides.css?v=" + pluginContext.getVersion();
    }

    /** 任何錯誤都回傳原本的內容，不影響文章顯示。 */
    public Mono<String> render(String html) {
        return Mono.defer(() -> {
            var site = site();
            var slugs = SlideCards.findSlugs(html, site);
            if (slugs.isEmpty()) {
                return Mono.just(html);
            }
            return slideService.listPublic()
                .filter(slide -> slugs.contains(slide.getSpec().getSlug()))
                .collectMap(slide -> slide.getSpec().getSlug(),
                    slide -> SlideCards.render(SlideView.of(slide, LocalDate.now())))
                .map(cards -> SlideCards.replace(html, site, cards, stylesheet));
        }).onErrorResume(e -> {
            log.warn("產生簡報卡片失敗，改用原本的內容", e);
            return Mono.just(html);
        });
    }

    private URI site() {
        try {
            var raw = externalUrl.getRaw();
            return raw == null ? null : raw.toURI();
        } catch (URISyntaxException e) {
            return null;
        }
    }
}
