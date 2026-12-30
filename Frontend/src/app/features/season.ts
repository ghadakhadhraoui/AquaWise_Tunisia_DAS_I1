import { chosenPlot, selectPlot } from '../core/farm-api';
import { DatePipe, DecimalPipe, TitleCasePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { efficiencyPercent, loadPlots, Plot, problem, saveEfficiency } from '../core/farm-api';
import { account, signIn, token } from '../core/login';
import { Card, Heading } from '../shared/presentation';
import { SeasonCrop, SeasonHistory } from './season-history/season-history';

interface Crop { id: number; name: string; code: string | null; seasonDays: number | null; plantingMonths: string | null }
interface Check { name: string; result: string; reason: string; source: string }
interface Planting { publicId: string; cropId: number; plantedOn: string; status: string }
interface WeekPlan {
  planId: string; revision: number; plantingId: string; demoData: boolean;
  inputs: { weatherProvider: string; weatherStale: boolean };
  days: { date: string; et0Mm: number; kc: number; rainMm: number | null; cropUseM3: number; grossM3: number | null }[];
  totals: { cropUseM3: number; grossM3: number | null };
}
interface Cover { lastCoveredDate: string | null; firstUncoveredDate: string | null }
interface Supply {
  source: { id: number; name: string; hasStorage: boolean; capacityM3: number | null };
  deliveries: { id: string; expectedDate: string; expectedVolumeM3?: number; receivedDate?: string; receivedVolumeM3?: number; volumeKind?: string; status: string; daysLate: number }[];
  latestReading: { volumeM3: number; readAt: string } | null;
  storageProjection: { status: string; confirmedOnly: Cover | null; withExpected: Cover | null; missing: string[] } | null;
  plannedDemandContext: { from: string; to: string; grossM3: number | null } | null;
  notes: string[];
}
interface Season {
  status: string; volumeBasis: string | null; climateSource: string | null; demoData: boolean | null; notes: string[];
  months: { month: string; seasonDays: number; lowM3: number; typicalM3: number; highM3: number; declaredDeliveriesM3: number; deliveriesWithUnknownVolume: number }[];
}

const MISSING: Record<string, string> = {
  storageReading: 'Enter the level of your basin.', newStorageReading: 'The last level is more than 7 days old. Enter a new one.',
  waterPlan: 'Compute the 7-day plan first.', efficiencyFraction: 'Set the irrigation efficiency of the plot, then compute the plan again.',
};

/** From the crop to the water supply: MS1, MS3, MS4 (with MS2) and MS5, for one plot. */
@Component({
  imports: [Card, Heading, FormsModule, RouterLink, DatePipe, DecimalPipe, TitleCasePipe, SeasonHistory],
  templateUrl: './season.html',
  styles: `
    :host {display:grid;gap:18px}
    .fields {display:flex;gap:14px;flex-wrap:wrap;align-items:end;margin-block:14px}
    .fields label {flex:1;min-width:150px;margin:0}
    .checks {display:grid;grid-template-columns:repeat(auto-fit,minmax(210px,1fr));gap:14px;list-style:none;margin:16px 0 0;padding:0}
    .checks li,.box {background:#eef7fb;border:2px solid #071f35;border-radius:14px;padding:14px}
    .checks p {margin:8px 0;overflow-wrap:anywhere}
    .result {display:inline-block;border:1.5px solid #071f35;border-radius:99px;padding:2px 10px;font-weight:700;font-size:.8rem;background:#fff}
    .result.PASS {background:#9ff0e6}
    .result.WARNING,.result.OVERDUE {background:#ffd9a8}
    .cover {display:grid;grid-template-columns:repeat(auto-fit,minmax(230px,1fr));gap:14px;margin:16px 0}
    .cover strong {display:block;font-size:1.4rem;color:#071f35;margin:4px 0}
    .turn {display:flex;gap:12px;align-items:center;flex-wrap:wrap;border-top:1px solid #bfd5e0;padding:12px 0}
    .turn span:nth-child(2) {flex:1;min-width:180px}
    .turn input {width:120px}
    .alert {color:#8b3219}
    .notes {margin:12px 0 0;padding-left:18px}
    small {overflow-wrap:anywhere}
    td,th {white-space:nowrap}
  `,
})
export class SeasonPage {
  readonly budgetOnly = location.pathname === '/water-budget';
  readonly account = account;
  readonly signIn = signIn;
  private readonly http = inject(HttpClient);
  readonly busy = signal('');
  readonly error = signal('');
  readonly message = signal('');
  readonly plots = signal<Plot[]>([]);
  readonly crops = signal<Crop[]>([]);
  readonly checks = signal<Check[]>([]);
  readonly plantings = signal<Planting[]>([]);
  readonly plan = signal<WeekPlan | null>(null);
  readonly plans = signal<WeekPlan[]>([]);
  readonly versions = signal<WeekPlan[]>([]);
  private readonly endpoint = '/api/ms4/api/v1/water-estimates/week';
  days: number | null = 7;
  validLength(): boolean {
    return this.days !== null && Number.isInteger(this.days) && this.days >= 1 && this.days <= 7;
  }
  readonly supply = signal<Supply | null>(null);
  readonly season = signal<Season | null>(null);
  readonly plotId = signal('');
  readonly plot = computed(() => this.plots().find(plot => plot.id === this.plotId()));
  readonly active = computed(() => this.plantings().find(planting => planting.status === 'ACTIVE'));
  /** What the seasonal history needs to calculate a new estimate. */
  readonly seasonCrop = computed<SeasonCrop | null>(() => {
    const planting = this.active();
    const crop = this.crops().find(item => item.id === planting?.cropId);
    return planting && crop?.seasonDays
      ? { plantingId: planting.publicId, cropName: crop.name, firstDay: planting.plantedOn, days: crop.seasonDays } : null;
  });
  readonly closedPlantings = computed(() => this.plantings().filter(row => row.status !== 'ACTIVE').map(row => row.publicId));
  readonly today = new Date().toLocaleDateString('sv-SE', { timeZone: 'Africa/Tunis' });
  cropId = 0;
  plantedOn = this.today;
  startDate = this.today;
  efficiency: number | null = null;
  months = 3;
  source = { name: '', hasStorage: true, capacityM3: null as number | null, levelM3: null as number | null };
  level: number | null = null;
  turn = { date: this.today, volume: null as number | null };
  received: Record<string, number | null> = {};

  constructor() {
    if (token()) void this.run('Loading', async () => {
      const [plots, crops] = await Promise.all([loadPlots(this.http), this.get<Crop[]>('/api/ms3/api/v1/crops')]);
      this.crops.set(crops.filter(crop => crop.code)); // Only these have a season, so a daily Kc
      const requested = Number(new URLSearchParams(location.search).get('cropId'));
      this.cropId = this.crops().find(c => c.id === requested)?.id ?? this.crops()[0]?.id ?? 0;
      this.plots.set(plots);
      if (plots.length) await this.open(chosenPlot(plots));
    });
  }

  async run(name: string, work: () => Promise<void>): Promise<void> {
    if (this.busy()) return;
    this.busy.set(name);
    this.error.set('');
    this.message.set('');
    try { await work(); } catch (error) { this.error.set(problem(error)); } finally { this.busy.set(''); }
  }

  private get<T>(url: string): Promise<T> { return firstValueFrom(this.http.get<T>(url)); }
  private send<T>(method: string, url: string, body?: unknown): Promise<T> { return firstValueFrom(this.http.request<T>(method, url, { body })); }

  choose(id: string): void { void this.run('Loading', () => this.open(id)); }

  private async open(id: string): Promise<void> {
    selectPlot(id);
    this.plotId.set(id);
    this.efficiency = efficiencyPercent(this.plot());
    this.source = {name: '', hasStorage: true, capacityM3: null, levelM3: null};
    this.level = null;
    this.received = {};
    this.turn = {date:this.today,volume:null};
    this.plans.set([]); this.versions.set([]); this.days = 7; this.startDate = this.today;
    this.checks.set([]); this.plantings.set([]); this.plan.set(null); this.supply.set(null); this.season.set(null);
    const [plantings, plans] = await Promise.all([
      this.get<Planting[]>(`/api/ms3/api/v1/plantings?plotId=${id}`),
      this.get<WeekPlan[]>(`/api/ms4/api/v1/water-estimates/week?plotId=${id}`),
    ]);
    this.plantings.set(plantings);
    this.plans.set(plans.filter(p => p.plantingId === this.active()?.publicId));
    this.selectWeek(this.plans()[0]?.planId ?? '');
    await this.loadSupply();
  }

  /** A farm without a source is normal: the page then shows the form. */
  private async loadSupply(): Promise<void> {
    try { this.supply.set(await this.get<Supply>(`/api/ms5/api/v1/water-supply-status?farmId=${this.plot()!.farmId}`)); }
    catch (error) {
      if ((error as { status?: number }).status !== 404) throw error;
      this.supply.set(null);
    }
  }

  setEfficiency(): void {
    void this.run('Saving', async () => {
      const saved = await saveEfficiency(this.http, this.plotId(), this.efficiency!);
      this.plots.update(plots => plots.map(plot => plot.id === saved.id ? saved : plot));
      this.efficiency = efficiencyPercent(saved);
      this.message.set('Efficiency saved. The irrigation method and the flow did not change.');
    });
  }

  assess(): void {
    void this.run('Checking', async () => {
      const answer = await this.send<{ checks: Check[] }>('POST', '/api/ms3/api/v1/crop-assessments',
        { plotId: this.plotId(), cropId: this.cropId, plantingDate: this.plantedOn });
      this.checks.set(answer.checks);
    });
  }

  plant(): void {
    void this.run('Saving', async () => {
      await this.send('POST', '/api/ms3/api/v1/plantings', { plotId: this.plotId(), cropId: this.cropId, plantedOn: this.plantedOn });
      await this.open(this.plotId());
      this.message.set('Planting registered.');
    });
  }

  close(status: 'HARVESTED' | 'ABANDONED'): void {
    if (!confirm('Close this planting? It cannot be opened again.')) return;
    void this.run('Saving', async () => {
      await this.send('PATCH', `/api/ms3/api/v1/plantings/${this.active()!.publicId}/status`, { status });
      await this.open(this.plotId());
    });
  }

  selectWeek(id: string): void {
    const saved = this.plans().find(p => p.planId === id) ?? null;
    this.plan.set(saved);
    this.versions.set([]);
    this.startDate = saved?.days[0]?.date ?? this.today;
    this.days = saved?.days.length ?? 7;
  }

  week(): void {
    if (!this.validLength() || !this.active() || !this.startDate) return;
    const date = this.startDate;
    const current = this.plans().find(p => p.days[0]?.date === date);
    if (current && !confirm('Recalculate the plan starting ' + date + ' and save a new revision?')) return;
    void this.run('Planning', async () => {
      const plan = current
        ? await this.send<WeekPlan>('PUT', this.endpoint + '/' + current.planId, {days: this.days})
        : await this.send<WeekPlan>('POST', this.endpoint,
            {plantingId: this.active()!.publicId, startDate: date, days: this.days});
      this.plans.update(rows => [plan, ...rows.filter(row => row.planId !== plan.planId)]);
      this.selectWeek(plan.planId);
      this.message.set('Revision ' + plan.revision + ' saved. Budget and journal updates can take a moment.');
      await this.refreshSupply();
    });
  }

  history(plan: WeekPlan): void {
    void this.run('Loading history', async () => {
      this.versions.set(await this.get<WeekPlan[]>(this.endpoint + '/' + plan.planId + '/revisions'));
    });
  }

  removeWeek(plan: WeekPlan): void {
    if (!confirm('Delete the plan starting ' + plan.days[0].date + '? Recorded irrigation will be kept.')) return;
    void this.run('Deleting', async () => {
      await this.send('DELETE', this.endpoint + '/' + plan.planId);
      this.plans.update(rows => rows.filter(row => row.planId !== plan.planId));
      this.selectWeek(this.plans()[0]?.planId ?? '');
      this.message.set('Plan deleted. Refresh the budget after the change reaches MS5.');
      await this.refreshSupply();
    });
  }

  private async refreshSupply(): Promise<void> {
    await new Promise(done => setTimeout(done, 1200));
    try { await this.loadSupply(); }
    catch { this.supply.set(null); this.error.set('MS5 could not refresh the budget. The plan change was saved.'); }
  }

  addSource(): void {
    void this.run('Saving', async () => {
      const { name, hasStorage, capacityM3, levelM3 } = this.source;
      await this.send('POST', '/api/ms5/api/v1/water-sources', {
        farmId: this.plot()!.farmId, name, type: hasStorage ? 'BASIN' : 'CANAL', region: 'Tunisia', hasStorage,
        capacityM3: hasStorage ? capacityM3 : null, currentLevelM3: hasStorage ? levelM3 : null,
      });
      await this.loadSupply();
    });
  }

  read(): void {
    void this.run('Saving', async () => {
      await this.send('POST', '/api/ms5/api/v1/storage-readings', { farmId: this.plot()!.farmId, volumeM3: this.level });
      this.level = null;
      await this.loadSupply();
    });
  }

  addTurn(): void {
    void this.run('Saving', async () => {
      await this.send('POST', '/api/ms5/api/v1/water-deliveries',
        { farmId: this.plot()!.farmId, expectedDate: this.turn.date, expectedVolumeM3: this.turn.volume });
      await this.loadSupply();
    });
  }

  /** The field shows the expected volume first. An empty field means that the volume is unknown. */
  confirmTurn(id: string, expected?: number): void {
    void this.run('Saving', async () => {
      await this.send('PATCH', `/api/ms5/api/v1/water-deliveries/${id}/received`, { receivedDate: this.today, volumeM3: id in this.received ? this.received[id] : expected ?? null });
      await this.loadSupply();
    });
  }

  removeTurn(id: string): void {
    void this.run('Saving', async () => {
      await this.send('DELETE', `/api/ms5/api/v1/water-deliveries/${id}`);
      await this.loadSupply();
    });
  }

  loadSeason(): void {
    void this.run('Reading ten past years', async () => {
      this.season.set(await this.get<Season>(`/api/ms5/api/v1/seasonal-water-budget?plantingId=${this.active()!.publicId}&months=${this.months}`));
    });
  }

  cropName(id: number): string { return this.crops().find(crop => crop.id === id)?.name ?? 'Crop ' + id; }
  missing(key: string): string { return MISSING[key] ?? key; }
}
