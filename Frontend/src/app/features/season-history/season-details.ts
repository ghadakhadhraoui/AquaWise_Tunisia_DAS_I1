import { DatePipe, DecimalPipe, TitleCasePipe } from '@angular/common';
import { Component, computed, input, linkedSignal } from '@angular/core';
import {
  monthName,
  SavedSeason,
  SCENARIO_COLORS,
  SCENARIO_NAMES,
  SeasonMonth,
} from '../../core/season-api';
import { BarChart, BarGroup, BarSeries } from '../../shared/bar-chart';
import { Card } from '../../shared/presentation';

export type Volume = 'grossM3' | 'cropUseM3';

/** One saved estimate exactly as MS4 returned it: totals, charts, inputs and every value in a table. */
@Component({
  selector: 'aw-season-details',
  imports: [BarChart, Card, DatePipe, DecimalPipe, TitleCasePipe],
  templateUrl: './season-details.html',
  styleUrl: './season-history.css',
})
export class SeasonDetails {
  readonly estimate = input.required<SavedSeason>();
  readonly closed = input(false);

  readonly names = SCENARIO_NAMES;
  readonly colors = SCENARIO_COLORS;
  readonly monthName = monthName;
  readonly grossKnown = computed(() => this.estimate().inputs.efficiencyFraction != null);
  /** Water to apply when the efficiency is known; else only the crop use can be shown. */
  readonly volume = linkedSignal<Volume>(() => (this.grossKnown() ? 'grossM3' : 'cropUseM3'));

  readonly groups = computed<BarGroup[]>(() =>
    this.estimate().scenarios[0].months.map((month) => ({
      label: monthName(month.month),
      note: isPartial(month) ? `${month.seasonDays} of ${month.daysInMonth} days` : undefined,
    })),
  );
  readonly hasPartialMonth = computed(() => this.estimate().scenarios[0].months.some(isPartial));
  readonly demand = computed(() => this.series((month) => month[this.volume()]));
  readonly et0 = computed(() => this.series((month) => month.pastMonthEt0Mm));

  private series(value: (month: SeasonMonth) => number | null): BarSeries[] {
    return this.estimate().scenarios.map(({ scenario, months }) => ({
      name: SCENARIO_NAMES[scenario],
      color: SCENARIO_COLORS[scenario],
      values: months.map(value),
    }));
  }
}

const isPartial = (month: SeasonMonth) => month.seasonDays < month.daysInMonth;
