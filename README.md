# 簡報頁 Halo Slides

一個 [Halo 2.x](https://www.halo.run) 外掛，在部落格公開你講過的簡報。

- `/slides`：簡報列表，最近講過的在前，可以用主題篩選
- `/slides/{代稱}`：線上預覽、場次紀錄（活動、主辦單位、主題、照片、錄影）、相關文章
- `/talks`：演講實績，集中列出每場活動的主辦單位、主題與活動照片，給想邀請演講或合作的單位看
- 一份簡報可以掛很多場次，首次發表與最近使用日期自動計算
- 後台「內容 → 簡報」新增與編輯，未公開的簡報只有後台看得到

- 文章或單頁裡，把簡報網址單獨貼成一段，會自動變成簡報卡片
- 後台顯示每份簡報被開啟的次數
- `/slides.json`：給程式讀的公開簡報與場次資料
- 搭配官方 MCP Server 外掛，可以讓 AI 助理新增簡報與場次

需求：Halo **2.28.0 以上**。

## 安裝

1. 從 [Releases](https://github.com/dogbone0714/halo-slides/releases) 下載 JAR，或自行建置。
2. Halo 後台 → 外掛 → 安裝 → 上傳 JAR，啟用。
3. 到「外觀 → 選單」把 `/slides`、`/talks` 加進網站選單。

如果已經有網址是 `/slides` 或 `/talks` 的單頁，請先改掉它的網址代稱。

## 哪些簡報可以直接預覽

| 簡報連結 | 行為 |
|---|---|
| `.pdf` | 電腦上直接預覽；手機瀏覽器大多不支援內嵌 PDF，改顯示封面與「開啟簡報」 |
| Google 簡報 | 自動轉成內嵌網址，檔案要開放「知道連結的人可檢視」 |
| Canva 公開檢視連結（`/view`） | 自動轉成內嵌網址 |
| 其他 | 顯示「開啟簡報」，或在「自訂內嵌網址」填平台提供的網址 |

## 文章內嵌卡片

在文章中讓 `https://你的網域/slides/代稱`（或 `/slides/代稱`）自己成為一段，前台就會顯示成卡片。夾在句子裡的連結不受影響，未公開或不存在的簡報會保留原本的連結。後台簡報選單的「複製文章卡片連結」可以直接複製網址。

## 開啟次數

「開啟簡報」會經過 `/slides/{代稱}/open`，記一次後轉到簡報網址。只記總數，不記錄 IP 或任何訪客資料；自報身分的爬蟲和瀏覽器預先載入不計。頁面上的內嵌預覽也不計。

## 讓 AI 管理簡報（MCP，選用）

安裝官方 [MCP Server](https://github.com/halo-dev/plugin-mcp-server) 1.3.0 以上後會自動提供：

| 工具 | 用途 |
|---|---|
| `list_slides` | 列出簡報，可依關鍵字、標籤、公開狀態篩選，含開啟次數 |
| `get_slide` | 查看單一簡報與所有場次 |
| `create_slide` | 新增簡報，預設不公開 |
| `update_slide` | 修改簡報或切換公開狀態 |
| `add_talk` | 新增場次 |
| `update_talk` | 修改場次的主辦單位、主題、照片、錄影等 |

新工具不會自動加入既有金鑰，請到「工具 → MCP 服務」勾選要開放的工具。不提供刪除工具，請到後台刪除。

## 給主題開發者

主題有提供 `templates/layout.html`（Halo 2.26 的頁面布局契約）時，頁面會沿用主題的頁首與頁尾。也可以在主題放 `slides.html`、`slide.html`、`talks.html` 完全覆蓋。

| 模板 | 變數 |
|---|---|
| 共用 | `pageTitle`、`pageDescription` |
| `slides.html` | `slides`、`topics`（`name`、`count`）、`activeTopic`、`total` |
| `slide.html` | `slide`、`relatedPosts`（`title`、`permalink`） |
| `talks.html` | `talks`（場次欄位加上 `slideSlug`）、`organizers` |

簡報欄位：`title`、`slug`、`summary`、`cover`、`deckUrl`、`embedKind`（`PDF` / `FRAME`）、`embedUrl`、`topics`、`language`、`talks`（`date`、`event`、`organizer`、`topic`、`photos`、`eventUrl`、`videoUrl`）、`hasVideo`、`presentedCount`、`firstPresented`、`latestPresented`。

## 開發

需要 JDK 21、Node 22、pnpm 10。

```bash
./gradlew build        # 輸出在 build/libs/
./gradlew haloServer   # 用 Docker 啟動載入本外掛的 Halo
```

推送 `v0.1.0` 這類標籤後，GitHub Actions 會自動建置並發布到 Releases。

## 授權

[GPL-3.0](LICENSE)
