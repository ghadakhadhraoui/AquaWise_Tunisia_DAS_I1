import { Component, input } from '@angular/core';

/** Title of a page. Its actions are written between the tags and appear on the right. */
@Component({
  selector: 'aw-heading',
  template: `
    <div>
      <h1>{{ title() }}</h1>
      @if (description()) {
        <p>{{ description() }}</p>
      }
    </div>
    <div class="actions"><ng-content /></div>
  `,
  styles: `
    :host {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: 12px 24px;
    }
    p {
      margin-top: 3px;
      max-width: 72ch;
    }
    .actions:empty {
      display: none;
    }
  `,
})
export class Heading {
  readonly title = input.required<string>();
  readonly description = input('');
}

/** One section of a page. Content marked with "card-actions" appears beside the title. */
@Component({
  selector: 'aw-card',
  styles: ':host { display: block; min-width: 0 }',
  template: `
    <section class="panel">
      <div class="panel-head">
        <div>
          <h2>{{ title() }}</h2>
          @if (subtitle()) {
            <p>{{ subtitle() }}</p>
          }
        </div>
        <ng-content select="[card-actions]" />
      </div>
      <ng-content />
    </section>
  `,
})
export class Card {
  readonly title = input.required<string>();
  readonly subtitle = input('');
}
