<script setup lang="ts">
import {
  Dialog,
  IconAddCircle,
  IconExternalLinkLine,
  IconPages,
  Toast,
  VButton,
  VCard,
  VDropdownItem,
  VEmpty,
  VEntity,
  VEntityContainer,
  VEntityField,
  VLoading,
  VPageHeader,
  VSpace,
  VStatusDot,
  VTag,
} from "@halo-dev/components";
import { computed, onMounted, ref } from "vue";
import SlideEditModal from "@/components/SlideEditModal.vue";
import { deleteSlide, latestTalk, listSlides, type Slide } from "@/api";

const MANAGE = ["plugin:halo-slides:manage"];

const slides = ref<Slide[]>([]);
const loading = ref(true);
const failed = ref(false);
const editing = ref<Slide>();
const editorVisible = ref(false);

const usedSlugs = computed(() =>
  slides.value
    .filter((s) => s.metadata.name !== editing.value?.metadata.name)
    .map((s) => s.spec.slug),
);

async function load() {
  failed.value = false;
  try {
    const key = (s: Slide) => latestTalk(s) || (s.metadata.creationTimestamp ?? "").slice(0, 10);
    slides.value = (await listSlides()).sort((a, b) => key(b).localeCompare(key(a)));
  } catch (e) {
    console.error(e);
    failed.value = true;
  } finally {
    loading.value = false;
  }
}

function openEditor(slide?: Slide) {
  editing.value = slide;
  editorVisible.value = true;
}

function openPage(path: string) {
  window.open(path, "_blank", "noopener");
}

function describe(slide: Slide) {
  const count = slide.spec.talks?.length ?? 0;
  if (!count) return "還沒有場次";
  const latest = latestTalk(slide);
  return latest ? `${count} 場，最近 ${latest}` : `${count} 場，尚未開始`;
}

function remove(slide: Slide) {
  Dialog.warning({
    title: `刪除「${slide.spec.title}」？`,
    description: "場次紀錄會一起刪除，無法復原。附件裡的簡報檔案不受影響。",
    confirmType: "danger",
    confirmText: "刪除",
    cancelText: "取消",
    async onConfirm() {
      await deleteSlide(slide.metadata.name);
      slides.value = slides.value.filter((s) => s.metadata.name !== slide.metadata.name);
      Toast.success("已刪除");
    },
  });
}

onMounted(load);
</script>

<template>
  <VPageHeader title="簡報">
    <template #icon><IconPages /></template>
    <template #actions>
      <VButton size="sm" @click="openPage('/slides')">
        <template #icon><IconExternalLinkLine /></template>
        查看簡報頁
      </VButton>
      <VButton size="sm" @click="openPage('/talks')">
        <template #icon><IconExternalLinkLine /></template>
        查看實績頁
      </VButton>
      <VButton v-permission="MANAGE" type="secondary" @click="openEditor()">
        <template #icon><IconAddCircle /></template>
        新增簡報
      </VButton>
    </template>
  </VPageHeader>

  <div class="m-0 md:m-4">
    <VCard :body-class="['!p-0']">
      <VLoading v-if="loading" />
      <VEmpty v-else-if="failed" title="簡報載入失敗" message="請檢查網路連線後再試一次。">
        <template #actions><VButton @click="load">重新載入</VButton></template>
      </VEmpty>
      <VEmpty v-else-if="!slides.length" title="還沒有簡報" message="新增第一份簡報，它會出現在 /slides 頁面。">
        <template #actions>
          <VButton v-permission="MANAGE" type="secondary" @click="openEditor()">新增簡報</VButton>
        </template>
      </VEmpty>
      <VEntityContainer v-else>
        <VEntity v-for="slide in slides" :key="slide.metadata.name">
          <template #start>
            <VEntityField :title="slide.spec.title" :description="`/slides/${slide.spec.slug}`">
              <template v-if="slide.spec.topics?.length" #extra>
                <VSpace>
                  <VTag v-for="topic in slide.spec.topics" :key="topic">{{ topic }}</VTag>
                </VSpace>
              </template>
            </VEntityField>
          </template>
          <template #end>
            <VEntityField :description="describe(slide)" />
            <VEntityField>
              <template #description>
                <VStatusDot
                  :state="slide.spec.published ? 'success' : 'default'"
                  :text="slide.spec.published ? '公開' : '未公開'"
                />
              </template>
            </VEntityField>
          </template>
          <template #dropdownItems>
            <VDropdownItem v-if="slide.spec.published" @click="openPage(`/slides/${slide.spec.slug}`)">
              查看
            </VDropdownItem>
            <VDropdownItem v-permission="MANAGE" @click="openEditor(slide)">編輯</VDropdownItem>
            <VDropdownItem v-permission="MANAGE" type="danger" @click="remove(slide)">刪除</VDropdownItem>
          </template>
        </VEntity>
      </VEntityContainer>
    </VCard>
  </div>

  <SlideEditModal
    v-if="editorVisible"
    :slide="editing"
    :used-slugs="usedSlugs"
    @close="editorVisible = false"
    @saved="load"
  />
</template>
