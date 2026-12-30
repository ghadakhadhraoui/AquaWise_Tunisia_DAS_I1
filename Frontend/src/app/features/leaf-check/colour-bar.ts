import { booleanAttribute, Component, computed, input } from '@angular/core';
import { LeafCheck } from '../../core/leaf-api';

/** Green, yellow and brown shares of one check, as one bar. "small" is the version for the table. */
@Component({
  selector: 'aw-colour-bar',
  template: `
    <div class="bar" aria-hidden="true">
      @for (part of parts(); track part.name) {
        @if (part.value) {
          <i [style.flex-grow]="part.value" [style.background]="part.colour"></i>
        }
      }
    </div>
    @if (small()) {
      <span class="visually-hidden">{{ spoken() }}</span>
    } @else {
      <dl class="stats">
        @for (part of parts(); track part.name) {
          <div>
            <dt><i [style.background]="part.colour"></i>{{ part.name }}</dt>
            <dd>{{ part.value }} <small>%</small></dd>
          </div>
        }
      </dl>
    }
  `,
  styles: `
    :host {
      position: relative;
      display: block;
    }
    .bar {
      display: flex;
      gap: 2px;
      height: 14px;
    }
    .bar i {
      min-width: 2px;
      border-radius: 2px;
    }
    .stats {
      margin-top: 14px;
      grid-template-columns: repeat(3, minmax(0, 1fr));
    }
    dt i {
      display: inline-block;
      width: 9px;
      height: 9px;
      margin-right: 6px;
      border-radius: 2px;
    }
    :host(.small) .bar {
      width: 120px;
      height: 9px;
    }
  `,
  host: { '[class.small]': 'small()' },
})
export class ColourBar {
  readonly check = input.required<LeafCheck>();
  readonly small = input(false, { transform: booleanAttribute });
  readonly parts = computed(() => [
    { name: 'Green', value: this.check().greenPercent, colour: 'var(--leaf-green)' },
    { name: 'Yellow', value: this.check().yellowPercent, colour: 'var(--leaf-yellow)' },
    { name: 'Brown', value: this.check().brownPercent, colour: 'var(--leaf-brown)' },
  ]);
  readonly spoken = computed(() =>
    this.parts()
      .map((part) => `${part.name} ${part.value} %`)
      .join(', '),
  );
}
