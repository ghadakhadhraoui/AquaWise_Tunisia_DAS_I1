import { Component, input } from '@angular/core';


@Component({
  selector: 'aw-heading',
  template: '<div class="heading"><div><ng-content select="[heading-meta]" /><h1>{{ title() }}</h1>@if (description()) {<p>{{ description() }}</p>}</div><ng-content /></div>',
})
export class Heading {
  readonly title = input.required<string>();
  readonly description = input('');
}

@Component({
  selector: 'aw-card',
  styles: ':host { display:block; min-width:0 }',
  template: '<section class="card"><h2>{{ title() }}</h2>@if (subtitle()) {<p class="sub">{{ subtitle() }}</p>}<ng-content /></section>',
})
export class Card {
  readonly title = input.required<string>();
  readonly subtitle = input('');
}
