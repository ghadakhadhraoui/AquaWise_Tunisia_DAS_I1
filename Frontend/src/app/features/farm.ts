import { FarmMap } from './farm-map';
import { DecimalPipe, TitleCasePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Plot, IrrigationMethod, problem, selectPlot } from '../core/farm-api';
import { Heading, Card } from '../shared/presentation';
import { account } from '../core/login';
import { Icon } from '../shared/icon';
import { SignIn } from '../shared/sign-in';

interface Farm {
  id: string;
  name: string;
  areaM2: number;
  latitude: number;
  longitude: number;
}
@Component({
  imports: [
    FarmMap,
    Heading,
    Card,
    SignIn,
    Icon,
    FormsModule,
    RouterLink,
    DecimalPipe,
    TitleCasePipe,
  ],
  templateUrl: './farm.html',
  styleUrl: './farm.css',
})
export class FarmPage {
  account = account;
  select = selectPlot;
  readonly methods: IrrigationMethod[] = ['DRIP', 'SPRINKLER', 'SURFACE', 'OTHER'];
  /** The form that is open: a new farm, a new plot, or none. */
  readonly adding = signal<'' | 'farm' | 'plot'>('');
  selected() {
    return this.farms().find((farm) => farm.id === this.id);
  }
  toggle(form: 'farm' | 'plot') {
    this.adding.update((open) => (open === form ? '' : form));
  }
  api = '/api/ms1/api/v1';
  http = inject(HttpClient);
  farms = signal<Farm[]>([]);
  plots = signal<Plot[]>([]);
  busy = signal(false);
  error = signal('');
  id = '';
  farm = {
    name: '',
    areaM2: null,
    latitude: null as number | null,
    longitude: null as number | null,
  };
  plot = {
    name: '',
    areaM2: null,
    efficiency: null as number | null,
    method: null as IrrigationMethod | null,
    flow: null as number | null,
  };

  editingId = signal('');
  setup = {
    method: null as IrrigationMethod | null,
    efficiency: null as number | null,
    flow: null as number | null,
  };

  editIrrigation(p: Plot) {
    this.setup = {
      method: p.irrigationMethod ?? null,
      efficiency:
        p.efficiencyFraction == null ? null : Number((p.efficiencyFraction * 100).toFixed(4)),
      flow: p.flowLps ?? null,
    };
    this.editingId.set(p.id);
  }

  saveIrrigation() {
    void this.run(async () => {
      await firstValueFrom(
        this.http.put(this.api + '/plots/' + this.editingId() + '/irrigation-setup', {
          irrigationMethod: this.setup.method,
          efficiencyFraction:
            this.setup.efficiency == null ? null : Number((this.setup.efficiency / 100).toFixed(6)),
          flowLps: this.setup.flow,
        }),
      );
      this.editingId.set('');
      await this.open(this.id);
    });
  }
  constructor() {
    if (account()) void this.run(() => this.load());
  }
  async run(work: () => Promise<void>) {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    try {
      await work();
    } catch (e) {
      this.error.set(problem(e));
    } finally {
      this.busy.set(false);
    }
  }
  async load() {
    const rows = await firstValueFrom(this.http.get<Farm[]>(this.api + '/farms'));
    this.farms.set(rows);
    this.id ||= rows[0]?.id ?? '';
    if (this.id) await this.open(this.id);
  }
  async open(id: string) {
    this.id = id;
    this.plots.set([]);
    this.editingId.set('');
    this.plots.set(
      await firstValueFrom(this.http.get<Plot[]>(this.api + '/farms/' + id + '/plots')),
    );
  }
  setLocation(point: { latitude: number; longitude: number }) {
    Object.assign(this.farm, point);
  }
  showFarmDirectory() {
    document.getElementById('farm-directory')?.scrollIntoView({ block: 'nearest' });
  }
  choose(id: string) {
    void this.run(() => this.open(id));
  }
  addFarm() {
    void this.run(async () => {
      const row = await firstValueFrom(this.http.post<Farm>(this.api + '/farms', this.farm));
      this.id = row.id;
      this.farm = { name: '', areaM2: null, latitude: null, longitude: null };
      this.adding.set('');
      await this.load();
    });
  }
  addPlot() {
    void this.run(async () => {
      const { name, areaM2, efficiency, method, flow } = this.plot;
      const row = await firstValueFrom(
        this.http.post<Plot>(this.api + '/farms/' + this.id + '/plots', {
          name,
          areaM2,
          irrigationMethod: method,
          flowLps: flow,
          efficiencyFraction: efficiency == null ? null : Number((efficiency / 100).toFixed(6)),
        }),
      );
      selectPlot(row.id);
      this.plot = { name: '', areaM2: null, efficiency: null, method: null, flow: null };
      this.adding.set('');
      await this.open(this.id);
    });
  }
  archive(p: Plot) {
    void this.run(async () => {
      await firstValueFrom(
        this.http.patch(this.api + '/plots/' + p.id + '/archived', { archived: !p.archived }),
      );
      await this.open(this.id);
    });
  }
}
