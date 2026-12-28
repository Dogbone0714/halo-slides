package io.github.dogbone0714.slides;

/** 可以直接回報給操作者的錯誤。 */
public class SlideException extends RuntimeException {

    private final String code;

    public SlideException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
