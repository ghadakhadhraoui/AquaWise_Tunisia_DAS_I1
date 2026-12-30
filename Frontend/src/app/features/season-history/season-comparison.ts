import { DecimalPipe } from '@angular/common';
import { Component, computed, input, linkedSignal, signal } from '@angular/core';
import {
  Difference,
  InputChange,
  MonthComparison,
  monthName,
  Scenario,
  SCENARIO_NAMES,
  SCENARIOS,
  SeasonComparison,
  SeasonSummary,
} from '../../core/season-api';
import { BarChart, BarGroup, BarSeries } from '../../shared/bar-chart';
import { Card } from '../../shared/presentation';
import { Volume } from './season-details';

const FIELDS: Record<string, string> = {
  plantingId: 'Planting',
  fromMonth: 'First month asked',
  months: 'Number of months asked',
  cropCode: 'Crop',
  cropProfileVersion: 'Crop profile version',
  kcSource: 'Source of the crop coefficients',
  seasonFirstDay: 'First day in the field',
  seasonLastDay: 'Last day in the field',
  areaM2: 'Area (m²)',
  efficiencyFraction: 'Irrigation efficiency',
  latitude: 'Latitude',
  longitude: 'Longitude',
  climateProvider: 'Climate source',
  climateFromYear: 'Climate from year',
  climateToYear: 'Climate to year',
  daysInMonth: 'Days in the month',
  seasonDays: 'Crop days',
  pastMonthEt0Mm: 'ET₀, whole month (mm)',
  meanKc: 'Mean Kc',
};

/** Two saved estimates side by side. MS4 calculated every difference: nothing is recalculated here. */
@Component({
  selector: 'aw-season-comparison',
  imports: [BarChart, Card, DecimalPipe],
  templateUrl: './season-comparison.html',
  styleUrl: './season-history.css',
})
export class SeasonComparisonView {
  readonly comparison = input.required<SeasonComparison>();
  readonly first = input.required<SeasonSummary>();
  readonly second = input.required<SeasonSummary>();

  readonly scenarios = SCENARIOS;
  readonly names = SCENARIO_NAMES;
  readonly monthName = monthName;
  readonly scenario = signal<Scenario>('TYPICAL');
  readonly result = computed(() =>
    this.comparison().scenarios.find((item) => item.scenario === this.scenario())!,
  );
  readonly grossKnown = computed(() => this.result().grossM3.change != null);
  readonly volume = linkedSignal<Volume>(() => (this.grossKnown() ? 'grossM3' : 'cropUseM3'));

  readonly groups = computed<BarGroup[]>(() =>
    this.result().months.map((month) => ({ label: this.pair(month) })),
  );
  readonly series = computed<BarSeries[]>(() => {
    const months = this.result().months;
    return [
      {
        name: 'A',
        color: 'var(--chart-a)',
        values: months.map((month) => month[this.volume()].first),
      },
      {
        name: 'B',
        color: 'var(--chart-b)',
        values: months.map((month) => month[this.volume()].second),
      },
    ];
  });

  /** The same month of two years is written once with both years. */
  pair(month: MonthComparison): string {
    return month.firstMonth === month.secondMonth
      ? monthName(month.firstMonth)
      : `${monthName(month.firstMonth)} / ${month.secondMonth.slice(0, 4)}`;
  }

  name(estimate: SeasonSummary): string {
    return estimate.label ?? 'Estimate without a label';
  }

  field(change: InputChange): string {
    return FIELDS[change.field] ?? change.field;
  }

  value(change: InputChange, text: string | null): string {
    if (text == null) return 'Unknown';
    if (change.field === 'efficiencyFraction')
      return `${Number((Number(text) * 100).toFixed(4))} %`;
    if (change.field === 'fromMonth') return monthName(text);
    if (change.field === 'pastMonthEt0Mm') return Number(text).toFixed(2);
    if (change.field === 'meanKc') return Number(text).toFixed(3);
    if (change.field === 'plantingId') return text.slice(0, 8);
    return text;
  }

  sharedMonths(): string {
    return this.result()
      .months.map((month) => this.pair(month))
      .join(', ');
  }

  monthsLeftOut(months: string[]): string {
    return months.map(monthName).join(', ');
  }

  direction(difference: Difference): string {
    const change = difference.change ?? 0;
    return change > 0 ? 'B is higher' : change < 0 ? 'B is lower' : 'No difference';
  }
}
