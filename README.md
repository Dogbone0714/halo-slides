# 簡報頁 Halo Slides

一個 [Halo 2.x](https://www.halo.run) 外掛，在部落格公開你講過的簡報。

- `/slides`：簡報列表，最近講過的在前，可以用主題篩選
- `/slides/{代稱}`：線上預覽、場次紀錄（活動、主辦單位、主題、照片、錄影）、相關文章
- `/talks`：演講實績，集中列出每場活動的主辦單位、主題與活動照片，給想邀請演講或合作的單位看
- 一份簡報可以掛很多場次，首次發表與最近使用日期自動計算
- 後台「內容 → 簡報」新增與編輯，未公開的簡報只有後台看得到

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
