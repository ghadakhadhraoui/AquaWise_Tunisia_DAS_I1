import { Component, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { account, loginError, token } from '../core/login';
import { ConfirmService } from '../shared/confirm';
import { Card, Heading } from '../shared/presentation';
import { SignIn } from '../shared/sign-in';

import { chosenPlot, selectPlot } from '../core/farm-api';
import { loadPlots, Plot } from '../core/farm-api';
interface Day {
  plannedGrossM3: number | null;
  recordedM3: number | null;
  differenceM3: number | null;
  flag: string | null;
}
interface Entry {
  id: string;
  volumeM3: number | null;
  volumeKind: string;
  durationMin: number | null;
  flowLps: number | null;
  note: string;
}

@Component({
  imports: [Card, Heading, SignIn, FormsModule, RouterLink, DatePipe, DecimalPipe],
  templateUrl: './live.html',
  styleUrl: './live.css',
})
export class LivePage {
  readonly planner = location.pathname === '/water-planner';
  readonly journal = location.pathname === '/irrigation-journal';
  readonly today = new Date().toLocaleDateString('sv-SE', { timeZone: 'Africa/Tunis' });
  readonly account = account;
  private readonly confirm = inject(ConfirmService);
  readonly http = inject(HttpClient);
  readonly plots = signal<Plot[]>([]);
  readonly entries = signal<Entry[]>([]);
  readonly day = signal<Day | undefined>(undefined);
  readonly busy = signal(false);
  readonly error = signal(loginError());
  readonly message = signal('');
  readonly receipt = signal('');
  plotId = '';
  date = new Date().toLocaleDateString('sv-SE', { timeZone: 'Africa/Tunis' });
  et0: number | null = null;
  forecastEt0 = true;
  kc: number | null = null;
  efficiency: number | null = null;
  volume: number | null = null;
  byDuration = false;
  minutes: number | null = null;
  flow: number | null = null;
  note = '';
  editing = '';

  constructor() {
    if (token()) this.run(() => this.loadPlots());
  }

  async run(work: () => Promise<void>) {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.message.set('');
    try {
      if (!token()) {
        account.set('');
        throw Error('Session expired. Sign in again.');
      }
      await work();
    } catch (e) {
      if (e instanceof HttpErrorResponse) {
        if (e.status === 401) account.set('');
        this.error.set(
          e.status +
            ' · ' +
            (e.error?.detail ??
              (e.status === 403
                ? 'A farmer account and your own plot are required.'
                : 'Request failed. Check the service and try again.')),
        );
      } else this.error.set(String(e));
    } finally {
      this.busy.set(false);
    }
  }

  private async loadPlots() {
    const plots = await loadPlots(this.http);
    this.plots.set(plots);
    this.plotId = chosenPlot(plots);
    if (this.plotId) await this.refresh();
  }

  reload() {
    this.run(() => this.refresh());
  }
  private async refresh(expectedGross?: number) {
    selectPlot(this.plotId);
    const fraction = this.plots().find((p) => p.id === this.plotId)?.efficiencyFraction;
    this.efficiency = fraction ? fraction * 100 : null;
    this.kc = this.et0 = this.volume = null;
    this.cancelEdit();
    this.receipt.set('');
    this.day.set(undefined);
    this.entries.set([]);
    if (!this.date) return;
    if (!this.journal && this.date === this.today) {
      try {
        const daily = await firstValueFrom(
          this.http.get<{ kc: number }>('/api/ms3/api/v1/crops/plots/' + this.plotId + '/daily-kc'),
        );
        this.kc = daily.kc;
      } catch {
        // Manual Kc remains available for plots without an active crop.
      }
    }
    const params = { plotId: this.plotId, from: this.date, to: this.date };
    const api = '/api/ms6/api/v1/';
    this.entries.set(
      await firstValueFrom(this.http.get<Entry[]>(api + 'irrigation-records', { params })),
    );
    for (let attempt = 0; attempt < 8; attempt++) {
      const result = await firstValueFrom(
        this.http.get<{ days: Day[] }>(api + 'irrigation-analytics', { params }),
      );
      this.day.set(result.days[0]);
      const gross = this.day()?.plannedGrossM3;
      if (expectedGross == null || (gross != null && Math.abs(expectedGross - gross) < 1e-6)) break;
      await new Promise((done) => setTimeout(done, 350));
    }
  }

  plan() {
    this.run(async () => {
      if (!this.efficiency || !this.kc || (!this.forecastEt0 && this.et0 == null))
        throw Error('Complete the plan inputs.');
      const plan = await firstValueFrom(
        this.http.post<{
          grossM3: number;
          et0Mm: number;
          et0Source: string;
          staleWeather: boolean | null;
          demoWeather: boolean | null;
        }>('/api/ms4/api/v1/water-plans', {
          plotId: this.plotId,
          date: this.date,
          et0: this.forecastEt0 ? null : this.et0,
          kc: this.kc,
          efficiency: this.efficiency! / 100,
        }),
      );
      const source =
        plan.et0Source === 'MANUAL'
          ? 'entered by you'
          : plan.et0Source +
            (plan.demoWeather ? ', simulated' : plan.staleWeather ? ', saved forecast' : '');
      this.message.set(
        `Plan saved: ${plan.grossM3.toFixed(2)} m³ to apply, with ET₀ ${plan.et0Mm} mm (${source}).`,
      );
      await this.refresh(plan.grossM3);
    });
  }

  /** The journal holds water that was applied, so not for tomorrow. Dates are written 2026-12-30: text order is date order. */
  future(): boolean {
    return this.date > this.today;
  }

  /** MORE_THAN_PLAN → More than plan */
  sentence(flag: string): string {
    const text = flag.replaceAll('_', ' ').toLowerCase();
    return text.charAt(0).toUpperCase() + text.slice(1);
  }

  cancelEdit() {
    this.note = this.editing = '';
    this.byDuration = false;
    this.minutes = this.flow = this.volume = null;
  }

  edit(row: Entry) {
    this.editing = row.id;
    this.note = row.note ?? '';
    this.byDuration = row.volumeKind !== 'DECLARED';
    this.volume = this.byDuration ? null : row.volumeM3;
    this.minutes = row.durationMin;
    this.flow = row.flowLps;
  }

  save() {
    this.run(async () => {
      const url = '/api/ms6/api/v1/irrigation-records';
      const quantity = this.byDuration
        ? { durationMin: this.minutes, flowLps: this.flow }
        : { volumeM3: this.volume };
      const data = { plotId: this.plotId, date: this.date, ...quantity, note: this.note };
      const creating = !this.editing;
      const saved = await firstValueFrom(
        creating
          ? this.http.post<Entry>(url, data)
          : this.http.put<Entry>(url + '/' + this.editing, data),
      );
      this.message.set(creating ? 'Journal entry saved.' : 'Journal entry updated.');
      await this.refresh();
      if (creating) {
        for (let n = 0; n < 8; n++) {
          try {
            await firstValueFrom(this.http.get('/api/ms5/api/v1/irrigation-receipts/' + saved.id));
            this.receipt.set('Your water budget includes this entry.');
            return;
          } catch (e) {
            if (!(e instanceof HttpErrorResponse) || e.status !== 404) break;
            await new Promise((done) => setTimeout(done, 350));
          }
        }
        this.receipt.set(
          'Your water budget has not confirmed this entry yet. Refresh in a moment.',
        );
      }
    });
  }

  async remove(id: string) {
    if (
      !(await this.confirm.ask({
        title: 'Delete this journal entry?',
        text: 'The recorded water of this day will be recalculated without it.',
        action: 'Delete entry',
        danger: true,
      }))
    )
      return;
    void this.run(async () => {
      await firstValueFrom(this.http.delete('/api/ms6/api/v1/irrigation-records/' + id));
      await this.refresh();
    });
  }
}
