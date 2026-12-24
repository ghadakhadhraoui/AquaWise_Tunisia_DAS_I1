import { Component, computed, input } from '@angular/core';

const PATHS = {
  "overview": "M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z",
  "farm": "m2 11 10-8 10 8 M5 10v11h14V10 M9 21v-7h6v7",
  "weather": "M8 16a5 5 0 1 1 4-8 5 5 0 1 1 3 9H7 M5 3v2 M1 7l2 1",
  "crop": "M12 21V10 M12 16C4 16 3 11 3 7c6 0 9 4 9 9z M12 12c0-6 4-9 9-9 0 6-3 9-9 9z",
  "water": "M12 2c-2 5-8 10-8 14a8 8 0 0 0 16 0c0-4-6-9-8-14z M8 16c0 2 1 3 3 3",
  "budget": "M4 21V11h4v10z M10 21V7h4v14z M16 21V3h4v18z",
  "journal": "M5 3h14v18H5z M9 8h6 M9 12h6 M9 16h4",
  "leaf": "M4 20C1 7 11 4 21 3c0 12-5 18-14 14 M4 21l12-12",
  "settings": "M12 3l3 2 4 1 1 4 1 3-3 3-1 4-5 1-4-2-4-1-1-5 2-4 1-4z M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0",
  "bell": "M5 16l2-3V9a5 5 0 0 1 10 0v4l2 3v1H5z M10 20h4",
  "pin": "M12 22S4 14 4 9a8 8 0 1 1 16 0c0 5-8 13-8 13z M14 9a2 2 0 1 1-4 0 2 2 0 0 1 4 0",
  "sun": "M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0 M12 1v3 M12 20v3 M1 12h3 M20 12h3 M4 4l2 2 M18 18l2 2 M4 20l2-2 M18 6l2-2",
  "calendar": "M3 5h18v16H3z M3 10h18 M7 2v6 M17 2v6",
  "menu": "M3 6h18 M3 12h18 M3 18h18",
  "plus": "M12 4v16 M4 12h16",
  "layers": "m2 8 10-5 10 5-10 5z M2 12l10 5 10-5 M2 16l10 5 10-5",
  "close": "m5 5 14 14 M19 5 5 19",
  "monitor": "M3 4h18v13H3z M8 21h8 M12 17v4 M6 11h3l2-4 2 6 2-2h3"
} as const;
export type IconName = keyof typeof PATHS;

@Component({
  selector: 'aw-icon',
  template: '<svg aria-hidden="true" [attr.width]="size()" [attr.height]="size()" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round"><path [attr.d]="path()"/></svg>',
})
export class Icon {
  readonly name = input.required<IconName>();
  readonly size = input(19);
  readonly path = computed(() => PATHS[this.name()]);
}
