package io.github.dogbone0714.slides;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.List;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;

/** 一份簡報。同一份簡報可以講很多場，場次記在 {@code spec.talks}。 */
@GVK(group = "slides.hhk.one", version = "v1alpha1", kind = "Slide",
    plural = "slides", singular = "slide")
public class Slide extends AbstractExtension {

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    private Spec spec = new Spec();

    public Spec getSpec() {
        return spec;
    }

    public void setSpec(Spec spec) {
        this.spec = spec;
    }

    @Schema(name = "SlideSpec")
    public static class Spec {
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 200)
        private String title;

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 100,
            pattern = "^[a-z0-9]+(-[a-z0-9]+)*$", description = "網址代稱，前台網址為 /slides/{slug}")
        private String slug;

        @Schema(maxLength = 1000)
        private String summary;

        private String cover;

        @Schema(description = "簡報連結：PDF、Google 簡報、Canva 或任何公開網址")
        private String deckUrl;

        @Schema(description = "自訂內嵌網址。留空時由 deckUrl 自動判斷")
        private String embedUrl;

        private List<String> topics = new ArrayList<>();

        private String language;

        @Schema(description = "相關文章的 metadata.name")
        private List<String> relatedPosts = new ArrayList<>();

        private List<Talk> talks = new ArrayList<>();

        private Boolean published = false;

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getSlug() {
            return slug;
        }

        public void setSlug(String slug) {
            this.slug = slug;
        }

        public String getSummary() {
            return summary;
        }

        public void setSummary(String summary) {
            this.summary = summary;
        }

        public String getCover() {
            return cover;
        }

        public void setCover(String cover) {
            this.cover = cover;
        }

        public String getDeckUrl() {
            return deckUrl;
        }

        public void setDeckUrl(String deckUrl) {
            this.deckUrl = deckUrl;
        }

        public String getEmbedUrl() {
            return embedUrl;
        }

        public void setEmbedUrl(String embedUrl) {
            this.embedUrl = embedUrl;
        }

        public List<String> getTopics() {
            return topics;
        }

        public void setTopics(List<String> topics) {
            this.topics = topics;
        }

        public String getLanguage() {
            return language;
        }

        public void setLanguage(String language) {
            this.language = language;
        }

        public List<String> getRelatedPosts() {
            return relatedPosts;
        }

        public void setRelatedPosts(List<String> relatedPosts) {
            this.relatedPosts = relatedPosts;
        }

        public List<Talk> getTalks() {
            return talks;
        }

        public void setTalks(List<Talk> talks) {
            this.talks = talks;
        }

        public Boolean getPublished() {
            return published;
        }

        public void setPublished(Boolean published) {
            this.published = published;
        }
    }

    @Schema(name = "SlideTalk")
    public static class Talk {
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, pattern = "^\\d{4}-\\d{2}-\\d{2}$")
        private String date;

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1)
        private String event;

        private String organizer;

        @Schema(maxLength = 200, description = "這一場的主題，留空時使用簡報標題")
        private String topic;

        @Schema(description = "活動照片網址")
        private List<String> photos = new ArrayList<>();

        private String eventUrl;

        private String videoUrl;

        public String getDate() {
            return date;
        }

        public void setDate(String date) {
            this.date = date;
        }

        public String getEvent() {
            return event;
        }

        public void setEvent(String event) {
            this.event = event;
        }

        public String getOrganizer() {
            return organizer;
        }

        public void setOrganizer(String organizer) {
            this.organizer = organizer;
        }

        public String getTopic() {
            return topic;
        }

        public void setTopic(String topic) {
            this.topic = topic;
        }

        public List<String> getPhotos() {
            return photos;
        }

        public void setPhotos(List<String> photos) {
            this.photos = photos;
        }

        public String getEventUrl() {
            return eventUrl;
        }

        public void setEventUrl(String eventUrl) {
            this.eventUrl = eventUrl;
        }

        public String getVideoUrl() {
            return videoUrl;
        }

        public void setVideoUrl(String videoUrl) {
            this.videoUrl = videoUrl;
        }
    }
}
