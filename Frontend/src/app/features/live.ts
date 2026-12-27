import { Component, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { account, loginError, signIn, signOut, token } from '../core/login';
import { Card, Heading } from '../shared/presentation';

interface Plot { id: string; name: string; areaM2: number }
interface Day { plannedGrossM3: number | null; recordedM3: number | null; differenceM3: number | null; flag: string | null }
interface Entry { id: string; volumeM3: number | null; volumeKind: string; note: string }

@Component({
  imports: [Card, Heading, FormsModule, RouterLink],
  templateUrl: './live.html',
  styles: `
    :host {display:grid;gap:18px}
    .fields,.tools {display:flex;gap:14px;flex-wrap:wrap;align-items:end;margin-block:14px}
    .fields label {flex:1;min-width:140px}
    .values {display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:16px;margin:20px 0}
    .values strong {display:block;font-size:1.6rem;color:#071f35}
    .entry {display:flex;align-items:center;gap:15px;border-top:1px solid #bfd5e0;padding:12px 0;flex-wrap:wrap}
    .entry span {flex:1;overflow-wrap:anywhere}
    .alert {color:#8b3219}
    small {overflow-wrap:anywhere}
    .welcome {padding:2rem;min-height:270px;background:linear-gradient(to right,#d6eef7 45%,#d6eef700 75%),#d6eef7 url('/assets/v2/fields.svg') right center/60% auto no-repeat;border:2px solid #071f35;border-radius:18px;box-shadow:5px 5px 0 #071f35;display:grid;align-content:center;justify-items:start;gap:16px}
    .welcome h2,.welcome p {color:#071f35;max-width:410px;margin:0}
    .welcome h2 {font-size:2rem;line-height:1.15}
    .welcome button {background:#06c7b8;color:#071f35}
  `
})
export class LivePage {
  readonly account = account;
  readonly signIn = signIn;
  readonly signOut = signOut;
  readonly http = inject(HttpClient);
  readonly plots = signal<Plot[]>([]);
  readonly entries = signal<Entry[]>([]);
  readonly day = signal<Day | undefined>(undefined);
  readonly busy = signal(false);
  readonly error = signal(loginError());
  readonly message = signal('');
  readonly receipt = signal('');
  plotId = '';
  name = 'Olive terrace';
  area = 5000;
  date = new Date().toLocaleDateString('sv-SE', {timeZone: 'Africa/Tunis'});
  et0 = 6;
  forecastEt0 = true;
  kc = 1.15;
  efficiency = 90;
  volume = 60;
  note = 'Morning irrigation';
  editing = '';

  constructor() { if (token()) this.run(() => this.loadPlots()); }

  async run(work: () => Promise<void>) {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.message.set('');
    try {
      if (!token()) { account.set(''); throw Error('Session expired. Sign in again.'); }
      await work();
    } catch (e) {
      if (e instanceof HttpErrorResponse) {
        if (e.status === 401) account.set('');
        this.error.set(e.status + ' · ' + (e.error?.detail ?? (e.status === 403 ? 'A farmer account and your own plot are required.' : 'Request failed. Check the service and try again.')));
      } else this.error.set(String(e));
    } finally { this.busy.set(false); }
  }

  private async loadPlots() {
    const farms = await firstValueFrom(this.http.get<{id:string}[]>('/api/ms1/api/v1/farms'));
    const plots = (await Promise.all(farms.map(farm =>
      firstValueFrom(this.http.get<Plot[]>(`/api/ms1/api/v1/farms/${farm.id}/plots`))))).flat();
    this.plots.set(plots);
    this.plotId ||= plots[0]?.id ?? '';
    if (this.plotId) await this.refresh();
  }

  createPlot() {
    this.run(async () => {
      const farm = await firstValueFrom(this.http.post<{id:string}>('/api/ms1/api/v1/farms', {
        name: this.name + ' farm', latitude: 35.6781, longitude: 10.0963, areaM2: this.area
      }));
      const plot = await firstValueFrom(this.http.post<Plot>(`/api/ms1/api/v1/farms/${farm.id}/plots`, {
        name: this.name, areaM2: this.area
      }));
      this.plotId = plot.id;
      this.volume = 60;
      await this.loadPlots();
    });
  }

  reload() { this.run(() => this.refresh()); }
  private async refresh(expectedGross?: number) {
    this.editing = '';
    this.receipt.set('');
    this.day.set(undefined);
    this.entries.set([]);
    const params = {plotId: this.plotId, from: this.date, to: this.date};
    const api = '/api/ms6/api/v1/';
    this.entries.set(await firstValueFrom(this.http.get<Entry[]>(api + 'irrigation-records', {params})));
    for (let attempt = 0; attempt < 8; attempt++) {
      const result = await firstValueFrom(this.http.get<{days:Day[]}>(api + 'irrigation-analytics', {params}));
      this.day.set(result.days[0]);
      const gross = this.day()?.plannedGrossM3;
      if (expectedGross == null || (gross != null && Math.abs(expectedGross - gross) < 1e-6)) break;
      await new Promise(done => setTimeout(done, 350));
    }
  }

  plan() {
    this.run(async () => {
      const plan = await firstValueFrom(this.http.post<{grossM3:number; et0Mm:number; et0Source:string; staleWeather:boolean|null; demoWeather:boolean|null}>('/api/ms4/api/v1/water-plans', {
        plotId: this.plotId, date: this.date, et0: this.forecastEt0 ? null : this.et0, kc: this.kc, efficiency: this.efficiency / 100
      }));
      const source = plan.et0Source === 'MANUAL' ? 'entered by you'
        : 'from MS2, ' + plan.et0Source + (plan.demoWeather ? ', simulated' : plan.staleWeather ? ', saved forecast' : '');
      this.message.set(`MS4 saved a plan for ${plan.grossM3.toFixed(2)} m³ with ET₀ ${plan.et0Mm} mm (${source}). Refresh if delivery is pending.`);
      await this.refresh(plan.grossM3);
    });
  }

  edit(row: Entry) {
    this.editing = row.id;
    this.note = row.note ?? '';
    this.volume = row.volumeM3 ?? 0;
  }

  save() {
    this.run(async () => {
      const url = '/api/ms6/api/v1/irrigation-records';
      const data = {plotId: this.plotId, date: this.date, volumeM3: this.volume, note: this.note};
      const creating = !this.editing;
      const saved = await firstValueFrom(creating ? this.http.post<Entry>(url, data) :
        this.http.put<Entry>(url + '/' + this.editing, data));
      this.message.set(creating ? 'Journal entry saved.' : 'Journal entry updated.');
      await this.refresh();
      if (creating) {
        for (let n = 0; n < 8; n++) {
          try {
            const receipt = await firstValueFrom(this.http.get<{recordId:string}>('/api/ms5/api/v1/irrigation-receipts/' + saved.id));
            this.receipt.set('MS5 received the creation event for ' + receipt.recordId);
            return;
          } catch (e) {
            if (!(e instanceof HttpErrorResponse) || e.status !== 404) break;
            await new Promise(done => setTimeout(done, 350));
          }
        }
        this.receipt.set('MS5 receipt has not been confirmed.');
      }
    });
  }

  remove(id: string) {
    if (confirm('Delete this journal entry?')) this.run(async () => {
      await firstValueFrom(this.http.delete('/api/ms6/api/v1/irrigation-records/' + id));
      await this.refresh();
    });
  }
}
