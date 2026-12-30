import { afterRenderEffect, Component, ElementRef, inject, input, output } from '@angular/core';

export interface Tab {
  id: string;
  label: string;
  count?: number | null;
}

/** Accessible tabs: one tab stop, arrow keys to move. The page shows the panel with id "panel-<id>". */
@Component({
  selector: 'aw-tabs',
  template: `
    <div class="tabs" role="tablist" [attr.aria-label]="label()" (keydown)="keys($event)">
      @for (tab of tabs(); track tab.id) {
        <button
          type="button"
          role="tab"
          [id]="'tab-' + tab.id"
          [attr.aria-selected]="tab.id === selected()"
          [attr.aria-controls]="tab.id === selected() ? 'panel-' + tab.id : null"
          [tabindex]="tab.id === selected() ? 0 : -1"
          (click)="chosen.emit(tab.id)"
        >
          {{ tab.label }}
          @if (tab.count != null) {
            <span class="count">{{ tab.count }}</span>
          }
        </button>
      }
    </div>
  `,
  styles: ':host { display: block; min-width: 0 }',
})
export class Tabs {
  readonly tabs = input.required<readonly Tab[]>();
  readonly selected = input.required<string>();
  readonly label = input.required<string>();
  readonly chosen = output<string>();
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  constructor() {
    afterRenderEffect(() => {
      this.tabs(); // A counter that arrives later moves the tabs.
      this.reveal(this.selected());
    });
    // The labels become wider when the font arrives.
    void document.fonts?.ready.then(() => this.reveal(this.selected()));
  }

  /** On a phone the tabs scroll sideways: the selected one is always brought into view. */
  private reveal(id: string): void {
    const tab = this.host.nativeElement.querySelector<HTMLElement>(`#tab-${id}`);
    const list = tab?.parentElement;
    if (tab && list)
      list.scrollLeft = tab.offsetLeft - list.offsetLeft - (list.clientWidth - tab.offsetWidth) / 2;
  }

  keys(event: KeyboardEvent): void {
    const tabs = this.tabs();
    const now = tabs.findIndex((tab) => tab.id === this.selected());
    const next = { ArrowRight: now + 1, ArrowLeft: now - 1, Home: 0, End: tabs.length - 1 }[
      event.key
    ];
    if (next === undefined) return;
    event.preventDefault();
    const tab = tabs[(next + tabs.length) % tabs.length];
    this.chosen.emit(tab.id);
    this.host.nativeElement.querySelector<HTMLElement>(`#tab-${tab.id}`)?.focus();
  }
}
