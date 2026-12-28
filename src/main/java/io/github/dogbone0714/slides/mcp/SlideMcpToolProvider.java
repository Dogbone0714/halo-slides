package io.github.dogbone0714.slides.mcp;

import io.github.dogbone0714.slides.DeckEmbed;
import io.github.dogbone0714.slides.Slide;
import io.github.dogbone0714.slides.SlideException;
import io.github.dogbone0714.slides.SlideService;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.mcpserver.api.McpToolAnnotations;
import run.halo.mcpserver.api.McpToolDefinition;
import run.halo.mcpserver.api.McpToolProvider;
import run.halo.mcpserver.api.McpToolResult;

/**
 * 透過官方 MCP Server 管理簡報。
 * 刻意不提供刪除工具；能否呼叫由 MCP Server 存取金鑰的工具白名單決定。
 */
public class SlideMcpToolProvider implements McpToolProvider {

    static final int DEFAULT_LIMIT = 50;
    static final int MAX_LIMIT = 200;

    private static final String SLUG_PATTERN = "^[a-z0-9]+(-[a-z0-9]+)*$";

    private final SlideService slideService;

    public SlideMcpToolProvider(SlideService slideService) {
        this.slideService = slideService;
    }

    @Override
    public Flux<McpToolDefinition> tools() {
        return Flux.just(list(), get(), create(), update(), addTalk(), updateTalk());
    }

    private McpToolDefinition list() {
        return tool("list_slides", "List slide decks",
            "List slide decks, newest first, with talk count and how many times each deck was "
                + "opened. Drafts are included unless published is set.",
            "列出簡報", "列出簡報，可依關鍵字、主題標籤與公開狀態篩選，含開啟次數。",
            schema(Map.of(
                "keyword", text("Case-insensitive match on title, slug, summary, event or "
                    + "organizer.", 100),
                "topic", text("Exact topic tag.", 100),
                "published", bool("true for public decks only, false for drafts only."),
                "offset", integer("Number of matches to skip.", 0, Integer.MAX_VALUE),
                "limit", integer("Maximum items. Defaults to " + DEFAULT_LIMIT + ".", 1,
                    MAX_LIMIT))),
            McpToolAnnotations.readOnly("List slide decks"),
            args -> {
                var keyword = string(args, "keyword");
                var topic = string(args, "topic");
                var published = args.get("published");
                int offset = intArg(args, "offset", 0);
                int limit = Math.clamp(intArg(args, "limit", DEFAULT_LIMIT), 1, MAX_LIMIT);
                return Mono.zip(slideService.listAll().collectList(), slideService.opens())
                    .map(t -> {
                        var matches = t.getT1().stream()
                            .filter(s -> published == null
                                || published.equals(isPublished(s)))
                            .filter(s -> topic == null
                                || nonNull(s.getSpec().getTopics()).contains(topic))
                            .filter(s -> matches(s, keyword))
                            .sorted(Comparator.comparing(SlideMcpToolProvider::latestDate)
                                .reversed())
                            .toList();
                        return McpToolResult.success(Map.of(
                            "total", matches.size(),
                            "items", matches.stream().skip(offset).limit(limit)
                                .map(s -> summary(s, t.getT2())).toList()));
                    });
            });
    }

    private McpToolDefinition get() {
        return tool("get_slide", "Get slide deck",
            "Get one slide deck with all fields and talks. Each talk has an index for "
                + "update_talk.",
            "查看簡報", "查看單一簡報的完整資料與所有場次。",
            schema(Map.of("slug", slugArg("Slug of the deck, from list_slides.")), "slug"),
            McpToolAnnotations.readOnly("Get slide deck"),
            args -> slideService.findBySlug(string(args, "slug"))
                .switchIfEmpty(Mono.error(() -> new SlideException("NOT_FOUND",
                    "找不到代稱為 " + string(args, "slug") + " 的簡報")))
                .flatMap(this::result));
    }

    private McpToolDefinition create() {
        var props = slideFields();
        props.put("slug", slugArg("URL slug: the public page is /slides/{slug}. Use meaningful "
            + "English words."));
        props.put("published", bool("Whether to make it public immediately. Defaults to false "
            + "(draft)."));
        return tool("create_slide", "Create slide deck",
            "Create a slide deck. It stays a draft unless published is true. Add talks "
                + "afterwards with add_talk. Fails with CONFLICT if the slug is taken.",
            "新增簡報", "新增一份簡報，預設不公開。",
            schema(props, "title", "slug"),
            new McpToolAnnotations(false, false, false, false, "Create slide deck"),
            args -> {
                var spec = new Slide.Spec();
                spec.setSlug(string(args, "slug"));
                spec.setLanguage("zh-TW");
                applySlide(args, spec);
                return slideService.create(spec).flatMap(this::result);
            });
    }

    private McpToolDefinition update() {
        var props = slideFields();
        props.put("slug", slugArg("Current slug of the deck."));
        props.put("newSlug", slugArg("New slug. Existing links to the old address will break."));
        props.put("published", bool("true makes the deck and its talks public, false hides them."));
        return tool("update_slide", "Update slide deck",
            "Update the supplied fields; omitted fields are unchanged and an empty string clears "
                + "an optional field. topics and relatedPosts replace the whole list. Talks are "
                + "changed with add_talk and update_talk.",
            "修改簡報", "修改簡報的標題、連結、標籤、公開狀態等欄位。",
            schema(props, "slug"),
            new McpToolAnnotations(false, true, true, false, "Update slide deck"),
            args -> slideService.update(string(args, "slug"), spec -> {
                applySlide(args, spec);
                set(args, "newSlug", spec::setSlug);
            }).flatMap(this::result));
    }

    private McpToolDefinition addTalk() {
        var props = talkFields();
        props.put("slug", slugArg("Slug of the deck that was presented."));
        return tool("add_talk", "Add talk",
            "Add one event at which the deck was or will be presented. Past talks of public "
                + "decks appear on /talks. Rejects a duplicate with the same date and event.",
            "新增場次", "替簡報新增一場演講紀錄。",
            schema(props, "slug", "date", "event"),
            new McpToolAnnotations(false, false, false, false, "Add talk"),
            args -> slideService.update(string(args, "slug"), spec -> {
                var talk = new Slide.Talk();
                applyTalk(args, talk);
                var talks = new ArrayList<>(nonNull(spec.getTalks()));
                if (talks.stream().anyMatch(t -> Objects.equals(t.getDate(), talk.getDate())
                    && Objects.equals(t.getEvent(), talk.getEvent()))) {
                    throw new SlideException("CONFLICT", "這份簡報已經有同一天、同名的場次");
                }
                talks.add(talk);
                spec.setTalks(talks);
            }).flatMap(this::result));
    }

    private McpToolDefinition updateTalk() {
        var props = talkFields();
        props.put("slug", slugArg("Slug of the deck."));
        props.put("index", integer("Index of the talk, from get_slide.", 0, 10000));
        props.put("currentDate", text("Current date of that talk, to make sure the index still "
            + "points at the intended one. YYYY-MM-DD.", 10));
        return tool("update_talk", "Update talk",
            "Update the supplied fields of one talk; omitted fields are unchanged and an empty "
                + "string clears an optional field. photos replaces the whole list.",
            "修改場次", "修改某一場的主辦單位、主題、照片、錄影等資料。",
            schema(props, "slug", "index", "currentDate"),
            new McpToolAnnotations(false, true, true, false, "Update talk"),
            args -> slideService.update(string(args, "slug"), spec -> {
                var talks = nonNull(spec.getTalks());
                int index = intArg(args, "index", -1);
                if (index < 0 || index >= talks.size()
                    || !Objects.equals(talks.get(index).getDate(), string(args, "currentDate"))) {
                    throw new SlideException("NOT_FOUND",
                        "找不到這一場，請用 get_slide 重新確認 index 與日期");
                }
                applyTalk(args, talks.get(index));
            }).flatMap(this::result));
    }

    // ---- 寫入 ----

    private static void applySlide(Map<String, Object> args, Slide.Spec spec) {
        set(args, "title", value -> spec.setTitle(required(value, "標題")));
        set(args, "summary", spec::setSummary);
        set(args, "language", spec::setLanguage);
        setUrl(args, "deckUrl", spec::setDeckUrl);
        setUrl(args, "embedUrl", spec::setEmbedUrl);
        setUrl(args, "cover", spec::setCover);
        if (args.containsKey("topics")) {
            spec.setTopics(strings(args, "topics"));
        }
        if (args.containsKey("relatedPosts")) {
            spec.setRelatedPosts(strings(args, "relatedPosts"));
        }
        if (args.get("published") instanceof Boolean published) {
            spec.setPublished(published);
        }
    }

    private static void applyTalk(Map<String, Object> args, Slide.Talk talk) {
        set(args, "date", value -> {
            try {
                talk.setDate(LocalDate.parse(required(value, "日期")).toString());
            } catch (DateTimeParseException e) {
                throw new SlideException("INVALID_ARGUMENT", "日期要是 YYYY-MM-DD：" + value);
            }
        });
        set(args, "event", value -> talk.setEvent(required(value, "活動名稱")));
        set(args, "organizer", talk::setOrganizer);
        set(args, "topic", talk::setTopic);
        setUrl(args, "eventUrl", talk::setEventUrl);
        setUrl(args, "videoUrl", talk::setVideoUrl);
        if (args.containsKey("photos")) {
            talk.setPhotos(strings(args, "photos").stream()
                .map(url -> requireUrl(url, "photos")).toList());
        }
    }

    /** 有提供才設定；空字串代表清除。 */
    private static void set(Map<String, Object> args, String key, Consumer<String> setter) {
        if (args.get(key) instanceof String value) {
            setter.accept(value.isBlank() ? null : value.strip());
        }
    }

    private static void setUrl(Map<String, Object> args, String key, Consumer<String> setter) {
        set(args, key, value -> setter.accept(value == null ? null : requireUrl(value, key)));
    }

    private static String requireUrl(String value, String key) {
        var url = DeckEmbed.safeUrl(value);
        if (url == null) {
            throw new SlideException("INVALID_ARGUMENT",
                key + " 只接受 http(s) 網址或以 / 開頭的站內路徑");
        }
        return url;
    }

    private static String required(String value, String label) {
        if (value == null) {
            throw new SlideException("INVALID_ARGUMENT", label + "不能是空的");
        }
        return value;
    }

    // ---- 輸出 ----

    private Mono<McpToolResult> result(Slide slide) {
        return slideService.opens()
            .map(opens -> McpToolResult.success(Map.of("slide", detail(slide, opens))));
    }

    private static Map<String, Object> summary(Slide slide, Map<String, Long> opens) {
        var spec = slide.getSpec();
        var map = new LinkedHashMap<String, Object>();
        map.put("slug", spec.getSlug());
        map.put("title", spec.getTitle());
        map.put("path", "/slides/" + spec.getSlug());
        map.put("published", isPublished(slide));
        map.put("topics", nonNull(spec.getTopics()));
        map.put("talkCount", nonNull(spec.getTalks()).size());
        put(map, "latestTalkDate", nonNull(spec.getTalks()).stream().map(Slide.Talk::getDate)
            .filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null));
        map.put("opens", opens.getOrDefault(slide.getMetadata().getName(), 0L));
        return map;
    }

    private static Map<String, Object> detail(Slide slide, Map<String, Long> opens) {
        var spec = slide.getSpec();
        var map = summary(slide, opens);
        put(map, "summary", spec.getSummary());
        put(map, "deckUrl", spec.getDeckUrl());
        put(map, "embedUrl", spec.getEmbedUrl());
        put(map, "cover", spec.getCover());
        put(map, "language", spec.getLanguage());
        map.put("relatedPosts", nonNull(spec.getRelatedPosts()));
        var talks = new ArrayList<Map<String, Object>>();
        for (var talk : nonNull(spec.getTalks())) {
            var item = new LinkedHashMap<String, Object>();
            item.put("index", talks.size());
            put(item, "date", talk.getDate());
            put(item, "event", talk.getEvent());
            put(item, "organizer", talk.getOrganizer());
            put(item, "topic", talk.getTopic());
            put(item, "eventUrl", talk.getEventUrl());
            put(item, "videoUrl", talk.getVideoUrl());
            item.put("photos", nonNull(talk.getPhotos()));
            talks.add(item);
        }
        map.put("talks", talks);
        return map;
    }

    private static void put(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    private static boolean isPublished(Slide slide) {
        return Boolean.TRUE.equals(slide.getSpec().getPublished());
    }

    private static String latestDate(Slide slide) {
        var created = slide.getMetadata().getCreationTimestamp();
        return nonNull(slide.getSpec().getTalks()).stream().map(Slide.Talk::getDate)
            .filter(Objects::nonNull).max(Comparator.naturalOrder())
            .orElse(created == null ? "" : created.toString());
    }

    private static boolean matches(Slide slide, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        var k = keyword.strip().toLowerCase(Locale.ROOT);
        var spec = slide.getSpec();
        return Stream.concat(
                Stream.of(spec.getTitle(), spec.getSlug(), spec.getSummary()),
                nonNull(spec.getTalks()).stream()
                    .flatMap(t -> Stream.of(t.getEvent(), t.getOrganizer(), t.getTopic())
                        .filter(Objects::nonNull)))
            .filter(Objects::nonNull)
            .anyMatch(v -> v.toLowerCase(Locale.ROOT).contains(k));
    }

    private static <T> List<T> nonNull(List<T> list) {
        return list == null ? List.of() : list;
    }

    // ---- 輸入（型別與範圍已由 MCP Server 依 inputSchema 驗證） ----

    private static String string(Map<String, Object> args, String key) {
        return (String) args.get(key);
    }

    private static int intArg(Map<String, Object> args, String key, int fallback) {
        return args.get(key) instanceof Number n ? n.intValue() : fallback;
    }

    private static List<String> strings(Map<String, Object> args, String key) {
        return args.get(key) instanceof List<?> list
            ? list.stream().map(String::valueOf).map(String::strip)
                .filter(v -> !v.isEmpty()).distinct().toList()
            : List.of();
    }

    // ---- Schema ----

    private static McpToolDefinition tool(String name, String title, String description,
        String displayTitle, String displayDescription, Map<String, Object> inputSchema,
        McpToolAnnotations annotations,
        Function<Map<String, Object>, Mono<McpToolResult>> handler) {
        return McpToolDefinition.builder()
            .name(name)
            .title(title)
            .description(description)
            .displayTitle(displayTitle)
            .displayDescription(displayDescription)
            .category("簡報管理")
            .inputSchema(inputSchema)
            .annotations(annotations)
            // MCP Server 在此之前已經檢查過存取金鑰的工具白名單
            .permission(invocation -> Mono.just(true))
            .handler(invocation -> Mono.defer(() -> handler.apply(invocation.arguments()))
                .onErrorResume(SlideException.class,
                    e -> Mono.just(McpToolResult.error(e.code(), e.getMessage()))))
            .build();
    }

    private static Map<String, Object> slideFields() {
        var props = new LinkedHashMap<String, Object>();
        props.put("title", text("Title.", 200));
        props.put("summary", text("Short summary shown in lists and search results.", 1000));
        props.put("deckUrl", text("Deck URL: a PDF, or a public Google Slides or Canva view "
            + "link. Absolute http(s), or a path on this site such as /upload/a.pdf.", 2048));
        props.put("embedUrl", text("Only for other platforms: the URL to embed.", 2048));
        props.put("cover", text("Cover image URL.", 2048));
        props.put("topics", textList("Topic tags in the site's language."));
        props.put("language", text("Language of the deck, e.g. zh-TW.", 20));
        props.put("relatedPosts", textList("metadata.name of related posts, e.g. from "
            + "halo_list_posts."));
        return props;
    }

    private static Map<String, Object> talkFields() {
        var props = new LinkedHashMap<String, Object>();
        props.put("date", text("Date, YYYY-MM-DD.", 10));
        props.put("event", text("Event name.", 200));
        props.put("organizer", text("Host organization.", 200));
        props.put("topic", text("Topic of this talk. Defaults to the deck title.", 200));
        props.put("photos", textList("Photo URLs on this site or absolute http(s) URLs."));
        props.put("eventUrl", text("Event page URL.", 2048));
        props.put("videoUrl", text("Recording URL.", 2048));
        return props;
    }

    private static Map<String, Object> schema(Map<String, Object> props, String... required) {
        return Map.of("type", "object", "properties", props, "required", List.of(required),
            "additionalProperties", false);
    }

    private static Map<String, Object> slugArg(String description) {
        return Map.of("type", "string", "pattern", SLUG_PATTERN, "maxLength", 100,
            "description", description);
    }

    private static Map<String, Object> text(String description, int maxLength) {
        return Map.of("type", "string", "maxLength", maxLength, "description", description);
    }

    private static Map<String, Object> textList(String description) {
        return Map.of("type", "array", "maxItems", 50,
            "items", Map.of("type", "string", "maxLength", 2048), "description", description);
    }

    private static Map<String, Object> bool(String description) {
        return Map.of("type", "boolean", "description", description);
    }

    private static Map<String, Object> integer(String description, int min, int max) {
        return Map.of("type", "integer", "minimum", min, "maximum", max,
            "description", description);
    }
}
