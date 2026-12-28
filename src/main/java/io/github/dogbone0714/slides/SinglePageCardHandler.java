package io.github.dogbone0714.slides;

import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.theme.ReactiveSinglePageContentHandler;

@Component
public class SinglePageCardHandler implements ReactiveSinglePageContentHandler {

    private final SlideCardRenderer renderer;

    public SinglePageCardHandler(SlideCardRenderer renderer) {
        this.renderer = renderer;
    }

    @Override
    public Mono<SinglePageContentContext> handle(SinglePageContentContext context) {
        if (context.getContent() == null) {
            return Mono.just(context);
        }
        return renderer.render(context.getContent()).map(content -> {
            context.setContent(content);
            return context;
        });
    }
}
