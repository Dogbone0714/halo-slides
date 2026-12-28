import { axiosInstance } from "@halo-dev/api-client";

const BASE = "/apis/slides.hhk.one/v1alpha1";
const API = `${BASE}/slides`;

export interface Talk {
  date: string;
  event: string;
  organizer?: string;
  topic?: string;
  photos?: string[];
  eventUrl?: string;
  videoUrl?: string;
}

export interface SlideSpec {
  title: string;
  slug: string;
  summary?: string;
  cover?: string;
  deckUrl?: string;
  embedUrl?: string;
  topics?: string[];
  language?: string;
  relatedPosts?: string[];
  talks?: Talk[];
  published?: boolean;
}

export interface Slide {
  apiVersion: string;
  kind: "Slide";
  metadata: {
    name: string;
    generateName?: string;
    version?: number;
    creationTimestamp?: string;
    deletionTimestamp?: string;
  };
  spec: SlideSpec;
}

export async function listSlides(): Promise<Slide[]> {
  const { data } = await axiosInstance.get<{ items: Slide[] }>(API, {
    params: { page: 0, size: 0 },
  });
  return data.items.filter((s) => !s.metadata.deletionTimestamp);
}

/** 每份簡報的開啟次數，key 是 metadata.name。 */
export async function listOpens(): Promise<Record<string, number>> {
  const { data } = await axiosInstance.get<{
    items: { metadata: { name: string }; opens?: number }[];
  }>(`${BASE}/slidestats`, { params: { page: 0, size: 0 } });
  return Object.fromEntries(data.items.map((s) => [s.metadata.name, s.opens ?? 0]));
}

export async function saveSlide(slide: Slide | undefined, spec: SlideSpec): Promise<void> {
  if (slide) {
    await axiosInstance.put(`${API}/${slide.metadata.name}`, { ...slide, spec });
    return;
  }
  await axiosInstance.post(API, {
    apiVersion: "slides.hhk.one/v1alpha1",
    kind: "Slide",
    metadata: { name: "", generateName: "slide-" },
    spec,
  });
}

export async function deleteSlide(name: string): Promise<void> {
  await axiosInstance.delete(`${API}/${name}`);
}

/** 最近一次講過的日期，還沒發生的場次不算。 */
export function latestTalk(slide: Slide): string {
  const today = new Date().toLocaleDateString("sv-SE");
  return (
    (slide.spec.talks ?? [])
      .map((t) => t.date)
      .filter((date) => date <= today)
      .sort()
      .pop() ?? ""
  );
}
