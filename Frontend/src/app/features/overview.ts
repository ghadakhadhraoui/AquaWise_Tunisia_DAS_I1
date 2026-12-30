import { DatePipe, DecimalPipe, TitleCasePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import {
  chosenPlot,
  efficiencyPercent,
  loadPlots,
  Plot,
  problem,
  selectPlot,
} from '../core/farm-api';
import { account } from '../core/login';
import { Supply, today, WeekPlan } from '../core/water-models';
import { Card, Heading } from '../shared/presentation';
import { SignIn } from '../shared/sign-in';

interface Weather {
  weatherSnapshot: {
    provider: string;
    temperatureC: number | null;
    dailyRainMm: number | null;
    et0Mm: number | null;
  };
}
/** One part of the summary. Each part is read alone, so one stopped service does not hide the others. */
type Part<T> = { state: 'loading' | 'failed' } | { state: 'ready'; value: T | null };
const LOADING = { state: 'loading' } as const;

@Component({
  imports: [Heading, Card, SignIn, RouterLink, DatePipe, DecimalPipe, TitleCasePipe],
  templateUrl: './overview.html',
  styles:
    ':host { display: grid; grid-template-columns: minmax(0, 1fr); gap: 20px } .panel-head .field { width: min(100%, 300px) }',
})
export class Overview {
  private readonly http = inject(HttpClient);
  readonly account = account;
  readonly percent = efficiencyPercent;
  readonly plots = signal<Plot[] | null>(null);
  readonly error = signal('');
  readonly plotId = signal('');
  readonly plot = computed(() => this.plots()?.find((plot) => plot.id === this.plotId()));
  readonly area = computed(() => this.plots()?.reduce((sum, plot) => sum + plot.areaM2, 0) ?? 0);

  readonly weather = signal<Part<Weather>>(LOADING);
  readonly supply = signal<Part<Supply>>(LOADING);
  readonly plan =
    signal<Part<{ until: string; days: number; volume: number; gross: boolean }>>(LOADING);

  constructor() {
    if (!account()) return;
    loadPlots(this.http)
      .then((rows) => {
        this.plots.set(rows);
        if (rows.length) this.open(chosenPlot(rows));
      })
      .catch((error) => this.error.set(problem(error)));
  }

  open(id: string): void {
    selectPlot(id);
    this.plotId.set(id);
    void this.read(
      this.weather,
      id,
      `/api/ms2/api/v1/environment/farms/${id}/weather`,
      (value: Weather) => value,
    );
    void this.read(
      this.supply,
      id,
      `/api/ms5/api/v1/water-supply-status?farmId=${this.plot()!.farmId}`,
      (value: Supply) => value,
    );
    void this.read(
      this.plan,
      id,
      `/api/ms4/api/v1/water-estimates/week?plotId=${id}`,
      remainingWater,
    );
  }

  private async read<A, T>(
    target: { set(value: Part<T>): void },
    plotId: string,
    url: string,
    use: (answer: A) => T | null,
  ) {
    target.set(LOADING);
    let part: Part<T>;
    try {
      part = { state: 'ready', value: use(await firstValueFrom(this.http.get<A>(url))) };
    } catch (error) {
      // 404: nothing was declared yet. Any other error: the service did not answer.
      part =
        error instanceof HttpErrorResponse && error.status === 404
          ? { state: 'ready', value: null }
          : { state: 'failed' };
    }
    if (plotId === this.plotId()) target.set(part);
  }
}

/** The water of the newest saved plan that still has days to come, from today. */
export function remainingWater(plans: WeekPlan[]) {
  for (const plan of plans) {
    const days = plan.days.filter((day) => day.date >= today());
    if (!days.length) continue;
    const gross = days.every((day) => day.grossM3 != null);
    const volume = days.reduce((sum, day) => sum + (gross ? day.grossM3! : day.cropUseM3), 0);
    return { until: days[days.length - 1].date, days: days.length, volume, gross };
  }
  return null;
}
