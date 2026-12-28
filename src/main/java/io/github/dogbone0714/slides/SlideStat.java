package io.github.dogbone0714.slides;

import io.swagger.v3.oas.annotations.media.Schema;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;

/**
 * 簡報的開啟次數，metadata.name 與簡報相同。
 * 和 Slide 分開存，訪客開啟簡報才不會和後台編輯搶版本號。
 */
@GVK(group = "slides.hhk.one", version = "v1alpha1", kind = "SlideStat",
    plural = "slidestats", singular = "slidestat")
public class SlideStat extends AbstractExtension {

    @Schema(minimum = "0")
    private Long opens = 0L;

    public Long getOpens() {
        return opens;
    }

    public void setOpens(Long opens) {
        this.opens = opens;
    }
}
