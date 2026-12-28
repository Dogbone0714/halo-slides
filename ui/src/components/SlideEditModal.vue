<script setup lang="ts">
import { Toast, VButton, VModal, VSpace } from "@halo-dev/components";
import { ref } from "vue";
import { saveSlide, type Slide, type SlideSpec, type Talk } from "@/api";

const props = defineProps<{ slide?: Slide; usedSlugs: string[] }>();
const emit = defineEmits<{ close: []; saved: [] }>();

type FormData = Omit<SlideSpec, "topics"> & { topics?: string };

const FORM_ID = "halo-slides-form";
const modal = ref<InstanceType<typeof VModal> | null>(null);
const form = ref<{ node: { submit: () => void } } | null>(null);
const saving = ref(false);

const spec = props.slide?.spec;
const initial: FormData = JSON.parse(
  JSON.stringify({
    language: "zh-TW",
    published: true,
    relatedPosts: [],
    talks: [],
    ...spec,
    topics: (spec?.topics ?? []).join("、"),
  }),
);

function text(value?: string) {
  return value?.trim() || undefined;
}

async function submit(data: FormData) {
  const slug = data.slug.trim();
  if (props.usedSlugs.includes(slug)) {
    Toast.error(`網址代稱「${slug}」已經有其他簡報在用`);
    return;
  }
  saving.value = true;
  try {
    await saveSlide(props.slide, {
      title: data.title.trim(),
      slug,
      summary: text(data.summary),
      cover: text(data.cover),
      deckUrl: text(data.deckUrl),
      embedUrl: text(data.embedUrl),
      language: text(data.language),
      topics: [
        ...new Set((data.topics ?? "").split(/[、,，]/).map((t) => t.trim()).filter(Boolean)),
      ],
      relatedPosts: data.relatedPosts ?? [],
      talks: (data.talks ?? []).map((t: Talk) => ({
        date: t.date,
        event: t.event.trim(),
        organizer: text(t.organizer),
        topic: text(t.topic),
        photos: t.photos ?? [],
        eventUrl: text(t.eventUrl),
        videoUrl: text(t.videoUrl),
      })),
      published: !!data.published,
    });
    Toast.success("已儲存");
    emit("saved");
    modal.value?.close();
  } catch (e) {
    // 錯誤訊息由 Halo 的 axios 攔截器顯示，表單保持開啟讓使用者修改
    console.error(e);
  } finally {
    saving.value = false;
  }
}
</script>

<template>
  <VModal
    ref="modal"
    :title="slide ? '編輯簡報' : '新增簡報'"
    :width="720"
    @close="emit('close')"
  >
    <FormKit
      :id="FORM_ID"
      ref="form"
      type="form"
      :name="FORM_ID"
      :value="initial"
      :config="{ validationVisibility: 'submit' }"
      @submit="submit"
    >
      <FormKit type="text" name="title" label="標題" validation="required|length:1,200" />
      <FormKit
        type="text"
        name="slug"
        label="網址代稱"
        help="前台網址是 /slides/代稱。只能用小寫英文、數字和連字號，例如 sbom-training"
        :validation="[['required'], ['matches', /^[a-z0-9]+(-[a-z0-9]+)*$/]]"
        :validation-messages="{ matches: '只能用小寫英文、數字和連字號' }"
      />
      <FormKit type="textarea" name="summary" label="摘要" validation="length:0,1000" />
      <FormKit
        type="attachmentInput"
        name="deckUrl"
        label="簡報連結"
        help="可以選附件裡的 PDF，或貼上 Google 簡報、Canva 的公開連結，這幾種會自動顯示預覽"
      />
      <FormKit type="attachmentInput" name="cover" label="封面圖" :accepts="['image/*']" />
      <FormKit
        type="text"
        name="topics"
        label="主題標籤"
        help="多個標籤用頓號或逗號隔開，例如：創業、特殊選才"
      />
      <FormKit
        type="repeater"
        name="talks"
        label="場次"
        add-label="新增場次"
      >
        <FormKit type="date" name="date" label="日期" validation="required" />
        <FormKit type="text" name="event" label="活動名稱" validation="required" />
        <FormKit type="text" name="organizer" label="主辦單位" />
        <FormKit type="text" name="topic" label="主題" help="留空就用簡報標題" validation="length:0,200" />
        <FormKit type="attachment" name="photos" label="活動照片" :accepts="['image/*']" multiple />
        <FormKit type="url" name="eventUrl" label="活動連結" validation="url" />
        <FormKit type="url" name="videoUrl" label="錄影連結" validation="url" />
      </FormKit>
      <FormKit type="postSelect" name="relatedPosts" label="相關文章" multiple />
      <FormKit type="text" name="language" label="語言" />
      <FormKit
        type="text"
        name="embedUrl"
        label="自訂內嵌網址"
        help="通常留空就好。簡報放在其他平台、想在頁面內預覽時才需要填"
      />
      <FormKit type="checkbox" name="published" label="公開" help="取消勾選就只有後台看得到" />
    </FormKit>
    <template #footer>
      <VSpace>
        <VButton type="secondary" :loading="saving" @click="form?.node.submit()">
          儲存
        </VButton>
        <VButton @click="modal?.close()">取消</VButton>
      </VSpace>
    </template>
  </VModal>
</template>
