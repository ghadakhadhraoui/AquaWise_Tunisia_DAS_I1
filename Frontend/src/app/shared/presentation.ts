import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DemoStore } from '../core/demo-store';
import { DemoActions } from '../core/demo-actions';
import { DailyEstimate, displayDate, format, volume } from '../core/demo-model';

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

@Component({
  selector: 'aw-workspace-empty', imports: [RouterLink],
  template: '<div class="empty">@if (!store.farm()) {<h3>Add your first farm</h3><p>Start with a name and location.</p><button class="btn primary" (click)="actions.farm()">Add farm</button>} @else if (!store.plot()) {<h3>Add your first plot</h3><p>Set its area and irrigation method.</p><button class="btn primary" (click)="actions.plot()">Add plot</button>} @else {<h3>Register your first crop</h3><p>Review the sample environment, then choose a planting.</p><a class="btn link" routerLink="/weather-soil">Review conditions</a><a class="btn link" routerLink="/crop-advisor">Register a crop</a>}</div>',
})
export class WorkspaceEmpty {
  readonly store = inject(DemoStore);
  readonly actions = inject(DemoActions);
}

@Component({ selector: 'aw-demand-chart', templateUrl: './demand-chart.html' })
export class DemandChart {
  readonly days = input.required<DailyEstimate[]>();
  readonly step = computed(() => Math.ceil(Math.max(10, ...this.days().map(day => day.gross ?? 0)) / 20) * 5);
  readonly ticks = [4, 3, 2, 1, 0];
  readonly date = displayDate;
  readonly format = format;
  readonly volume = volume;
}

@Component({ selector: 'aw-balance-ring', templateUrl: './balance-ring.html' })
export class BalanceRing {
  readonly store = inject(DemoStore);
  readonly format = format;
  readonly volume = volume;
  readonly abs = Math.abs;
}
