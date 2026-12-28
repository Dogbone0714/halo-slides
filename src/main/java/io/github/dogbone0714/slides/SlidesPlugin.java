package io.github.dogbone0714.slides;

import org.springframework.stereotype.Component;
import run.halo.app.extension.Scheme;
import run.halo.app.extension.SchemeManager;
import run.halo.app.extension.index.IndexSpecs;
import run.halo.app.plugin.BasePlugin;
import run.halo.app.plugin.PluginContext;

@Component
public class SlidesPlugin extends BasePlugin {

    private final SchemeManager schemeManager;

    public SlidesPlugin(PluginContext pluginContext, SchemeManager schemeManager) {
        super(pluginContext);
        this.schemeManager = schemeManager;
    }

    @Override
    public void start() {
        // 網址代稱唯一，避免兩份簡報搶同一個網址
        schemeManager.register(Slide.class, specs ->
            specs.add(IndexSpecs.<Slide, String>single("spec.slug", String.class)
                .unique(true)
                .nullable(false)
                .indexFunc(slide -> slide.getSpec().getSlug())));
        schemeManager.register(SlideStat.class);
    }

    @Override
    public void stop() {
        schemeManager.unregister(Scheme.buildFromType(Slide.class));
        schemeManager.unregister(Scheme.buildFromType(SlideStat.class));
    }
}
