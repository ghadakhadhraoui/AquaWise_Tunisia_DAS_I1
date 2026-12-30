import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { LeafCheck, whyNoSuggestion } from '../../core/leaf-api';

/** The experimental part of a result: a candidate with its raw score, or the reason why there is none. */
@Component({
  selector: 'aw-leaf-suggestion',
  imports: [DecimalPipe],
  template: `
    <div class="head">
      <h3>Disease suggestion</h3>
      <span class="badge warn">Experimental</span>
    </div>
    @if (check().status === 'CLASSIFIED') {
      <p class="lead">Looks closest to</p>
      <p class="label">{{ check().candidateLabel }}</p>
      <p>
        Model score <span class="num">{{ check().modelScore | number: '1.2-2' }}</span> out of 1.
        This is not the chance that the answer is right.
      </p>
      @if (check().alternatives?.length) {
        <p>
          Next closest:
          @for (other of check().alternatives; track other.label; let last = $last) {
            {{ other.label }} (<span class="num">{{ other.modelScore | number: '1.2-2' }}</span
            >){{ last ? '' : ', ' }}
          }
        </p>
      }
      @if (healthy()) {
        <p class="notice warn">
          This does not show that the plant is healthy. The model can miss a disease.
        </p>
      }
    } @else {
      <p class="label none">No suggestion</p>
      <p>{{ reason() }}</p>
    }
    <details>
      <summary>How reliable is this?</summary>
      <ul class="notes">
        <li>
          It compares the photo with a fixed list of classes. It is not a diagnosis: ask an
          agronomist before you act.
        </li>
        <li>
          It did not pass our field test. In four sets of field photos it answered 15 % to 38 % of
          them, and 50 % to 96 % of these answers were right. None of the photos came from Tunisia.
        </li>
        <li>Model: {{ check().modelName }}, version {{ check().modelVersion }}.</li>
      </ul>
    </details>
  `,
  styles: `
    :host {
      display: grid;
      gap: 8px;
    }
    .head {
      display: flex;
      align-items: center;
      gap: 10px;
    }
    .lead {
      margin-top: 4px;
      font-size: 13px;
    }
    .label {
      margin-top: -6px;
      color: var(--text);
      font-size: 20px;
      font-weight: 600;
    }
    .label.none {
      margin-top: 2px;
      font-size: 16px;
    }
    details {
      margin-top: 4px;
    }
  `,
})
export class LeafSuggestion {
  readonly check = input.required<LeafCheck>();
  readonly healthy = computed(() => this.check().candidateLabel === 'Healthy leaf');
  readonly reason = computed(() => whyNoSuggestion(this.check()));
}
