import { definePlugin } from "@halo-dev/ui-shared";
import { IconPages } from "@halo-dev/components";
import { markRaw } from "vue";
import SlidesView from "./views/SlidesView.vue";

export default definePlugin({
  components: {},
  routes: [
    {
      parentName: "Root",
      route: {
        path: "/slides",
        name: "HaloSlides",
        component: SlidesView,
        meta: {
          title: "簡報",
          searchable: true,
          permissions: ["plugin:halo-slides:view"],
          menu: {
            name: "簡報",
            group: "content",
            icon: markRaw(IconPages),
            priority: 41,
          },
        },
      },
    },
  ],
  extensionPoints: {},
});
