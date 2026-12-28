package io.github.dogbone0714.slides;

import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.theme.ReactivePostContentHandler;

@Component
public class PostCardHandler implements ReactivePostContentHandler {

    private final SlideCardRenderer renderer;

    public PostCardHandler(SlideCardRenderer renderer) {
        this.renderer = renderer;
    }

    @Override
    public Mono<PostContentContext> handle(PostContentContext context) {
        if (context.getContent() == null) {
            return Mono.just(context);
        }
        return renderer.render(context.getContent()).map(content -> {
            context.setContent(content);
            return context;
        });
    }
}
