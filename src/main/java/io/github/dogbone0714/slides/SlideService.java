package io.github.dogbone0714.slides;

import java.time.Duration;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;

/** 簡報的讀寫與開啟次數。 */
@Component
public class SlideService {

    private final ReactiveExtensionClient client;

    public SlideService(ReactiveExtensionClient client) {
        this.client = client;
    }

    public Flux<Slide> listAll() {
        return client.listAll(Slide.class, new ListOptions(), Sort.unsorted())
            .filter(slide -> slide.getMetadata().getDeletionTimestamp() == null);
    }

    public Flux<Slide> listPublic() {
        return listAll().filter(SlideView::isPublic);
    }

    public Mono<Slide> findBySlug(String slug) {
        return listAll().filter(s -> s.getSpec().getSlug().equals(slug)).next();
    }

    public Mono<Slide> findPublic(String slug) {
        return findBySlug(slug).filter(SlideView::isPublic);
    }

    public Mono<Slide> create(Slide.Spec spec) {
        return requireFreeSlug(spec.getSlug()).then(Mono.defer(() -> {
            var slide = new Slide();
            var metadata = new Metadata();
            metadata.setGenerateName("slide-");
            slide.setMetadata(metadata);
            slide.setSpec(spec);
            return client.create(slide);
        }));
    }

    /** 依代稱取出最新版本，套用修改後存回；遇到版本衝突會重試。 */
    public Mono<Slide> update(String slug, Consumer<Slide.Spec> change) {
        return findBySlug(slug)
            .switchIfEmpty(Mono.error(() -> new SlideException("NOT_FOUND",
                "找不到代稱為 " + slug + " 的簡報")))
            .flatMap(slide -> {
                change.accept(slide.getSpec());
                var newSlug = slide.getSpec().getSlug();
                var check = newSlug.equals(slug) ? Mono.<Void>empty() : requireFreeSlug(newSlug);
                return check.then(Mono.defer(() -> client.update(slide)));
            })
            .retryWhen(Retry.backoff(3, Duration.ofMillis(50))
                .filter(OptimisticLockingFailureException.class::isInstance)
                .onRetryExhaustedThrow((spec, signal) -> signal.failure()));
    }

    private Mono<Void> requireFreeSlug(String slug) {
        return findBySlug(slug)
            .flatMap(existing -> Mono.<Void>error(new SlideException("CONFLICT",
                "代稱 " + slug + " 已經有其他簡報在用")));
    }

    /** 每份簡報的開啟次數，key 是 metadata.name。 */
    public Mono<Map<String, Long>> opens() {
        return client.listAll(SlideStat.class, new ListOptions(), Sort.unsorted())
            .collectMap(stat -> stat.getMetadata().getName(), SlideStat::getOpens);
    }

    public Mono<Void> recordOpen(Slide slide) {
        var name = slide.getMetadata().getName();
        return Mono.defer(() -> client.fetch(SlideStat.class, name)
                .flatMap(stat -> {
                    stat.setOpens((stat.getOpens() == null ? 0 : stat.getOpens()) + 1);
                    return client.update(stat);
                })
                .switchIfEmpty(Mono.defer(() -> {
                    var stat = new SlideStat();
                    var metadata = new Metadata();
                    metadata.setName(name);
                    stat.setMetadata(metadata);
                    stat.setOpens(1L);
                    return client.create(stat);
                })))
            // 同時有人開啟時會撞版本號，或同時建立第一筆，重試即可
            .retryWhen(Retry.backoff(8, Duration.ofMillis(20)))
            .then();
    }
}
