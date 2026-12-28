package io.github.dogbone0714.slides;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.content.Post;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.ExternalUrlSupplier;
import run.halo.app.plugin.PluginContext;
import run.halo.app.plugin.ReactiveSettingFetcher;
import run.halo.app.theme.TemplateNameResolver;
import run.halo.app.theme.router.ModelConst;

/**
 * 前台頁面 /slides、/slides/{slug} 與 /talks（演講實績）。
 * 主題若提供 slides.html、slide.html、talks.html 會優先使用主題的模板。
 */
@Configuration(proxyBeanMethods = false)
public class SlidesPageRouter {

    private static final Logger log = LoggerFactory.getLogger(SlidesPageRouter.class);

    private final ReactiveExtensionClient client;
    private final SlideService slideService;
    private final ExternalUrlSupplier externalUrl;
    private final ReactiveSettingFetcher settingFetcher;
    private final TemplateNameResolver templateNameResolver;
    private final String version;

    public SlidesPageRouter(ReactiveExtensionClient client, SlideService slideService,
        ExternalUrlSupplier externalUrl, ReactiveSettingFetcher settingFetcher,
        TemplateNameResolver templateNameResolver, PluginContext pluginContext) {
        this.client = client;
        this.slideService = slideService;
        this.externalUrl = externalUrl;
        this.settingFetcher = settingFetcher;
        this.templateNameResolver = templateNameResolver;
        this.version = pluginContext.getVersion();
    }

    @Bean
    RouterFunction<ServerResponse> slidesRoutes() {
        return RouterFunctions.route()
            .GET("/slides", this::list)
            .GET("/slides.json", this::json)
            .GET("/slides/{slug}", this::detail)
            .GET("/slides/{slug}/open", this::open)
            .GET("/talks", this::talks)
            .build();
    }

    private Mono<ServerResponse> list(ServerRequest request) {
        var topic = request.queryParam("topic").map(String::strip)
            .filter(t -> !t.isEmpty()).orElse(null);
        return Mono.zip(slideService.listPublic().collectList(), pageSetting("basic", "簡報")).flatMap(t -> {
            var today = LocalDate.now();
            var all = SlideView.sort(t.getT1(), today);
            var model = new HashMap<String, Object>(t.getT2());
            model.put("activeTopic", topic);
            model.put("topics", SlideView.topicCounts(all));
            model.put("total", all.size());
            model.put("slides", all.stream()
                .filter(s -> topic == null || SlideView.topics(s).contains(topic))
                .map(s -> SlideView.of(s, today)).toList());
            return render(request, "slides", model);
        });
    }

    private Mono<ServerResponse> detail(ServerRequest request) {
        var slug = request.pathVariable("slug");
        return slideService.findPublic(slug)
            .switchIfEmpty(Mono.error(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這份簡報")))
            .flatMap(slide -> Mono.zip(relatedPosts(slide), pageSetting("basic", "簡報")).flatMap(t -> {
                var model = new HashMap<String, Object>(t.getT2());
                model.put("slide", SlideView.of(slide, LocalDate.now()));
                model.put("relatedPosts", t.getT1());
                return render(request, "slide", model);
            }));
    }

    /** 記一次開啟次數後轉到簡報網址。計數失敗或太慢都不影響轉址。 */
    private Mono<ServerResponse> open(ServerRequest request) {
        return slideService.findPublic(request.pathVariable("slug"))
            .filter(slide -> DeckEmbed.safeUrl(slide.getSpec().getDeckUrl()) != null)
            .switchIfEmpty(Mono.error(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這份簡報")))
            .flatMap(slide -> {
                var count = isReader(request)
                    ? slideService.recordOpen(slide).timeout(Duration.ofSeconds(2))
                        .onErrorResume(e -> {
                            log.warn("記錄簡報開啟次數失敗：{}", e.toString());
                            return Mono.empty();
                        })
                    : Mono.<Void>empty();
                return count.then(Mono.defer(() -> ServerResponse.status(HttpStatus.FOUND)
                    .header("Location", encode(DeckEmbed.safeUrl(slide.getSpec().getDeckUrl())))
                    .header("X-Robots-Tag", "noindex")
                    .cacheControl(CacheControl.noStore())
                    .build()));
            });
    }

    /** 排除瀏覽器預先載入與自報身分的爬蟲。 */
    private static boolean isReader(ServerRequest request) {
        var headers = request.headers();
        var purpose = String.join(",", headers.header("Sec-Purpose"))
            + String.join(",", headers.header("Purpose"));
        var agent = String.join(" ", headers.header("User-Agent")).toLowerCase(Locale.ROOT);
        return !purpose.contains("prefetch") && !agent.isBlank()
            && !agent.matches(".*(bot|crawl|spider|slurp|preview|facebookexternalhit).*");
    }

    /** Location 只能有 ASCII，中文檔名要先編碼；已編碼的部分保持不變。 */
    static String encode(String url) {
        var out = new StringBuilder();
        for (byte b : url.getBytes(StandardCharsets.UTF_8)) {
            int c = b & 0xff;
            if (c <= 0x20 || c >= 0x7f) {
                out.append(String.format("%%%02X", c));
            } else {
                out.append((char) c);
            }
        }
        return out.toString();
    }

    private Mono<ServerResponse> json(ServerRequest request) {
        return slideService.listPublic().collectList().flatMap(slides -> {
            var today = LocalDate.now();
            var site = URI.create(
                externalUrl.getURL(request.exchange().getRequest()).toString());
            return ServerResponse.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header("Access-Control-Allow-Origin", "*")
                .bodyValue(SlidesJson.of(SlideView.sort(slides, today), site, today));
        });
    }

    private Mono<ServerResponse> talks(ServerRequest request) {
        return Mono.zip(slideService.listPublic().collectList(), pageSetting("talks", "演講實績")).flatMap(t -> {
            var talks = SlideView.pastTalks(t.getT1(), LocalDate.now());
            var model = new HashMap<String, Object>(t.getT2());
            model.put("talks", talks);
            model.put("organizers", SlideView.organizers(talks));
            return render(request, "talks", model);
        });
    }

    private Mono<ServerResponse> render(ServerRequest request, String template,
        Map<String, Object> model) {
        model.put(ModelConst.TEMPLATE_ID, template);
        model.put("assetVersion", version);
        return templateNameResolver.resolveTemplateNameOrDefault(request.exchange(), template)
            .flatMap(name -> ServerResponse.ok().render(name, model));
    }

    /** 只列出讀者看得到的文章，依後台選擇的順序。 */
    private Mono<List<Map<String, Object>>> relatedPosts(Slide slide) {
        var names = slide.getSpec().getRelatedPosts();
        return Flux.fromIterable(names == null ? List.of() : names)
            .concatMap(name -> client.fetch(Post.class, name))
            .filter(post -> post.isPublished() && !post.isDeleted()
                && Post.isPublic(post.getSpec())
                && post.getStatusOrDefault().getPermalink() != null)
            .map(post -> Map.<String, Object>of(
                "title", post.getSpec().getTitle(),
                "permalink", post.getStatusOrDefault().getPermalink()))
            .collectList();
    }

    private Mono<Map<String, Object>> pageSetting(String group, String defaultTitle) {
        return settingFetcher.getSettingValue(group)
            .map(node -> Map.<String, Object>of(
                "pageTitle", node.path("title").asString(defaultTitle),
                "pageDescription", node.path("description").asString("")))
            .defaultIfEmpty(Map.of("pageTitle", defaultTitle, "pageDescription", ""));
    }
}
