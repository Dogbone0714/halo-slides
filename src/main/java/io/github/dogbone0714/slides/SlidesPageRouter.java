package io.github.dogbone0714.slides;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.content.Post;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.ReactiveExtensionClient;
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

    private final ReactiveExtensionClient client;
    private final ReactiveSettingFetcher settingFetcher;
    private final TemplateNameResolver templateNameResolver;
    private final String version;

    public SlidesPageRouter(ReactiveExtensionClient client, ReactiveSettingFetcher settingFetcher,
        TemplateNameResolver templateNameResolver, PluginContext pluginContext) {
        this.client = client;
        this.settingFetcher = settingFetcher;
        this.templateNameResolver = templateNameResolver;
        this.version = pluginContext.getVersion();
    }

    @Bean
    RouterFunction<ServerResponse> slidesRoutes() {
        return RouterFunctions.route()
            .GET("/slides", this::list)
            .GET("/slides/{slug}", this::detail)
            .GET("/talks", this::talks)
            .build();
    }

    private Mono<ServerResponse> list(ServerRequest request) {
        var topic = request.queryParam("topic").map(String::strip)
            .filter(t -> !t.isEmpty()).orElse(null);
        return Mono.zip(publicSlides().collectList(), pageSetting("basic", "簡報")).flatMap(t -> {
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
        return publicSlides()
            .filter(s -> slug.equals(s.getSpec().getSlug()))
            .next()
            .switchIfEmpty(Mono.error(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這份簡報")))
            .flatMap(slide -> Mono.zip(relatedPosts(slide), pageSetting("basic", "簡報")).flatMap(t -> {
                var model = new HashMap<String, Object>(t.getT2());
                model.put("slide", SlideView.of(slide, LocalDate.now()));
                model.put("relatedPosts", t.getT1());
                return render(request, "slide", model);
            }));
    }

    private Mono<ServerResponse> talks(ServerRequest request) {
        return Mono.zip(publicSlides().collectList(), pageSetting("talks", "演講實績")).flatMap(t -> {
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

    private Flux<Slide> publicSlides() {
        return client.listAll(Slide.class, new ListOptions(), Sort.unsorted())
            .filter(SlideView::isPublic);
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
