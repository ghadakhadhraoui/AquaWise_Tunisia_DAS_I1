import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { problem } from '../core/farm-api';
import { account } from '../core/login';
import { Icon } from '../shared/icon';
import { Card, Heading } from '../shared/presentation';
import { SignIn } from '../shared/sign-in';

interface Farm {
  id: string;
  name: string;
  location: string;
  latitude: number;
  longitude: number;
  demoData: boolean;
}
interface Now {
  demoData: boolean;
  weatherSnapshot: {
    provider: string;
    temperatureC: number | null;
    dailyRainMm: number | null;
    windSpeedKmh: number | null;
    humidityPercent: number | null;
    et0Mm: number | null;
  };
  soilObservation: {
    pH: number | null;
    texture: string | null;
    clayPercent: number | null;
    sandPercent: number | null;
    dataKind: string;
    source: string;
  };
}
interface Week {
  provider: string;
  demoData: boolean;
  stale: boolean;
  days: {
    date: string;
    et0Mm: number | null;
    rainMm: number | null;
    temperatureC: number | null;
  }[];
}

import { chosenPlot, selectPlot } from '../core/farm-api';

export const SOIL_TEXTURES: Record<string, string> = {
  LIGHT: 'Light (sandy)',
  MEDIUM: 'Medium (loam)',
  HEAVY: 'Heavy (clay)',
};

@Component({
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, Icon, Card, Heading, SignIn],
  templateUrl: './environment.html',
  styleUrl: './environment.css',
})
export class Environment {
  readonly account = account;
  readonly texture = SOIL_TEXTURES;
  private readonly http = inject(HttpClient);
  private readonly api = '/api/ms2/api/v1/environment/farms';
  readonly farms = signal<Farm[]>([]);
  readonly farmId = signal('');
  readonly farm = computed(() => this.farms().find((farm) => farm.id === this.farmId()));
  readonly now = signal<Now | null>(null);
  readonly forecast = signal<Week | null>(null);
  readonly highest = computed(() =>
    Math.max(1, ...(this.forecast()?.days ?? []).map((day) => day.et0Mm ?? 0)),
  );
  readonly loading = signal(false);
  readonly error = signal('');

  constructor() {
    if (account()) void this.load();
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const farms = await firstValueFrom(this.http.get<Farm[]>(this.api));
      this.farms.set(farms);
      const id = this.farm()?.id ?? chosenPlot(farms);
      if (id) await this.open(id);
    } catch (error) {
      this.error.set(problem(error));
    } finally {
      this.loading.set(false);
    }
  }

  async open(id: string): Promise<void> {
    selectPlot(id);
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
      } catch (error) {
        if (id === this.farmId()) this.error.set(problem(error));
      }
    };
    await Promise.all([
      show<Now>('weather', (value) => this.now.set(value)),
      show<Week>('forecast', (value) => this.forecast.set(value)),
    ]);
    if (id === this.farmId()) this.loading.set(false);
  }
}
