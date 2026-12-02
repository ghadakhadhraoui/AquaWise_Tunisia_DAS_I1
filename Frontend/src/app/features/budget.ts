import { Component, computed, inject, signal } from '@angular/core';
import { DemoActions } from '../core/demo-actions';
import { addDay, displayDate, format, periodDays, SAMPLE_DAY, totalGross, volume } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { BalanceRing, Card, Heading, WorkspaceEmpty } from '../shared/presentation';

const SCENARIOS = { Low: 0.85, Typical: 1, High: 1.15 } as const;
type Scenario = keyof typeof SCENARIOS;

@Component({ imports: [Card, Heading, BalanceRing, WorkspaceEmpty], templateUrl: './budget.html' })
export class BudgetPage {
  readonly store = inject(DemoStore);
  readonly actions = inject(DemoActions);
  readonly options = Object.keys(SCENARIOS) as Scenario[];
  readonly scenario = signal<Scenario>('Typical');
  readonly periods = computed(() => {
    const planted = this.store.plots().filter(plot => plot.crop);
    const multiplier = SCENARIOS[this.scenario()];
    return [0, 30, 60].map(offset => {
      const start = addDay(SAMPLE_DAY, offset);
      const totals = planted.map(plot => totalGross(periodDays(plot, start, 30)));
      const gross = totals.length && totals.every(total => total !== null)
        ? totals.reduce<number>((sum, total) => sum + (total ?? 0), 0) * multiplier : null;
      return { start, gross };
    });
  });
  readonly future = computed(() => this.periods().some(period => period.gross === null)
    ? null : this.periods().reduce((sum, period) => sum + (period.gross ?? 0), 0));
  readonly format = format;
  readonly volume = volume;
  readonly date = displayDate;
  readonly abs = Math.abs;
}
