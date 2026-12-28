import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { addDay, displayDate, SAMPLE_DAY, WEEK_ET0, WEEK_RAIN } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { problem } from '../core/farm-api';
import { account, signIn } from '../core/login';
import { Icon } from '../shared/icon';
import { Card, Heading, WorkspaceEmpty } from '../shared/presentation';

interface Farm { id: string; name: string; location: string; latitude: number; longitude: number; demoData: boolean }
interface Now {
  demoData: boolean;
  weatherSnapshot: { provider: string; temperatureC: number | null; dailyRainMm: number | null; windSpeedKmh: number | null; humidityPercent: number | null; et0Mm: number | null };
  soilObservation: { pH: number | null; texture: string | null; clayPercent: number | null; sandPercent: number | null; dataKind: string; source: string };
}
interface Week {
  provider: string; demoData: boolean; stale: boolean;
  days: { date: string; et0Mm: number | null; rainMm: number | null; temperatureC: number | null }[];
}

/** Signed in: the weather and the soil of MS2. Signed out: the sample of the demo workspace. */
@Component({ imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, Icon, Card, Heading, WorkspaceEmpty], templateUrl: './environment.html' })
export class Environment {
  readonly store = inject(DemoStore);
  readonly weather = WEEK_ET0.map((et, i) => ({ day: displayDate(addDay(SAMPLE_DAY, i)),
    weekday: new Date(addDay(SAMPLE_DAY, i) + 'T00:00:00Z').toLocaleDateString('en', { weekday: 'short', timeZone: 'UTC' }), et, rain: WEEK_RAIN[i] }));
  readonly maxEt0 = Math.max(...WEEK_ET0);

  readonly account = account;
  readonly signIn = signIn;
  readonly texture: Record<string, string> = { LIGHT: 'Light (sandy)', MEDIUM: 'Medium (loam)', HEAVY: 'Heavy (clay)' };
  private readonly http = inject(HttpClient);
  private readonly api = '/api/ms2/api/v1/environment/farms';
  readonly farms = signal<Farm[]>([]);
  readonly farmId = signal('');
  readonly farm = computed(() => this.farms().find(farm => farm.id === this.farmId()));
  readonly now = signal<Now | null>(null);
  readonly forecast = signal<Week | null>(null);
  readonly highest = computed(() => Math.max(1, ...(this.forecast()?.days ?? []).map(day => day.et0Mm ?? 0)));
  readonly loading = signal(false);
  readonly error = signal('');

  constructor() { if (account()) void this.load(); }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const farms = await firstValueFrom(this.http.get<Farm[]>(this.api));
      farms.sort((a, b) => Number(a.demoData) - Number(b.demoData)); // The farmer's own plots first
      this.farms.set(farms);
      const id = this.farm()?.id ?? farms[0]?.id;
      if (id) await this.open(id);
    } catch (error) { this.error.set(problem(error)); } finally { this.loading.set(false); }
  }

  async open(id: string): Promise<void> {
    this.farmId.set(id);
    this.now.set(null);
    this.forecast.set(null);
    this.error.set('');
    this.loading.set(true);
    // Separate, so that the soil still shows when the forecast is down.
    const show = async <T>(path: string, set: (value: T) => void) => {
      try {
        const value = await firstValueFrom(this.http.get<T>(`${this.api}/${id}/${path}`));
        if (id === this.farmId()) set(value);
      } catch (error) { if (id === this.farmId()) this.error.set(problem(error)); }
    };
    await Promise.all([show<Now>('weather', value => this.now.set(value)), show<Week>('forecast', value => this.forecast.set(value))]);
    if (id === this.farmId()) this.loading.set(false);
  }
}
