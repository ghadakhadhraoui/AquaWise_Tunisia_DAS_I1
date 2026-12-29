import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { chosenPlot, selectPlot, loadPlots, Plot, problem } from '../core/farm-api';
import { account, signIn } from '../core/login';
import { Card, Heading } from '../shared/presentation';

interface Crop { id:number; code:string|null; name:string; seasonDays:number|null; plantingMonths:string|null }

@Component({imports:[Card, Heading, RouterLink, FormsModule], templateUrl:'./crops.html'})
export class CropsPage {
  readonly account = account;
  readonly signIn = signIn;
  readonly selectPlot = selectPlot;
  readonly plots = signal<Plot[]>([]);
  readonly crops = signal<Crop[]>([]);
  readonly error = signal('');
  readonly loaded = signal(false);
  plotId = '';
  query = '';
  constructor() {
    const http = inject(HttpClient);
    if (account()) Promise.all([loadPlots(http), firstValueFrom(http.get<Crop[]>('/api/ms3/api/v1/crops'))])
      .then(([plots,crops]) => {
        this.plotId = chosenPlot(plots);
        this.plots.set(plots);
        this.crops.set(crops);
        this.loaded.set(true);
      }).catch(e => this.error.set(problem(e)));
  }
}
