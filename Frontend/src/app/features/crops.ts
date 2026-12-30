import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { chosenPlot, loadPlots, Plot, problem, selectPlot } from '../core/farm-api';
import { account } from '../core/login';
import { MONTHS } from '../core/season-api';
import { Card, Heading } from '../shared/presentation';
import { SignIn } from '../shared/sign-in';

interface Crop {
  id: number;
  code: string | null;
  name: string;
  seasonDays: number | null;
  plantingMonths: string | null;
}

@Component({
  imports: [Card, Heading, RouterLink, FormsModule, SignIn],
  templateUrl: './crops.html',
  styles:
    ':host { display: grid; grid-template-columns: minmax(0, 1fr); gap: 20px } .fields { margin-bottom: 12px; max-width: 640px } td:last-child { text-align: end }',
})
export class CropsPage {
  readonly account = account;
  readonly selectPlot = selectPlot;
  readonly plots = signal<Plot[]>([]);
  readonly crops = signal<Crop[]>([]);
  readonly error = signal('');
  readonly loaded = signal(false);
  readonly query = signal('');
  readonly found = computed(() => {
    const query = this.query().trim().toLowerCase();
    return this.crops().filter((crop) => crop.name.toLowerCase().includes(query));
  });
  plotId = '';

  constructor() {
    const http = inject(HttpClient);
    if (!account()) return;
    Promise.all([loadPlots(http), firstValueFrom(http.get<Crop[]>('/api/ms3/api/v1/crops'))])
      .then(([plots, crops]) => {
        this.plotId = chosenPlot(plots);
        this.plots.set(plots);
        this.crops.set(crops);
        this.loaded.set(true);
      })
      .catch((error) => this.error.set(problem(error)));
  }

  /** The service sends month numbers: "4,5" becomes "Apr, May". */
  months(text: string | null): string {
    if (!text) return 'Unknown';
    return text
      .split(',')
      .map((number) => MONTHS[Number(number) - 1] ?? number)
      .join(', ');
  }
}
