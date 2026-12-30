import { DatePipe, DecimalPipe, TitleCasePipe } from '@angular/common';
import { Component, computed, input, linkedSignal } from '@angular/core';
import { monthName, SavedSeason, Scenario, SeasonMonth } from '../../core/season-api';
import { BarChart, BarGroup, BarSeries } from '../../shared/bar-chart';

export type Volume = 'grossM3' | 'cropUseM3';
/** LOW, TYPICAL and HIGH are ordered, so they are three steps of one blue. */
const COLORS: Record<Scenario, string> = { LOW: '#5aa7d0', TYPICAL: '#0369a1', HIGH: '#071f35' };
const NAMES: Record<Scenario, string> = { LOW: 'Low', TYPICAL: 'Typical', HIGH: 'High' };

/** One saved estimate exactly as MS4 returned it: totals, charts, inputs and every value in a table. */
@Component({
  selector: 'aw-season-details',
  imports: [BarChart, DatePipe, DecimalPipe, TitleCasePipe],
  templateUrl: './season-details.html',
  styleUrl: './season-history.css',
})
export class SeasonDetails {
  readonly estimate = input.required<SavedSeason>();
  readonly closed = input(false);

  readonly names = NAMES;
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
      name: NAMES[scenario],
      color: COLORS[scenario],
      values: months.map(value),
    }));
  }
}

const isPartial = (month: SeasonMonth) => month.seasonDays < month.daysInMonth;
