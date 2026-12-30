import { DatePipe, DecimalPipe, TitleCasePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import {
  chosenPlot,
  efficiencyPercent,
  loadPlots,
  Plot,
  problem,
  saveEfficiency,
  selectPlot,
} from '../core/farm-api';
import { account, token } from '../core/login';
import { monthName, SCENARIO_COLORS } from '../core/season-api';
import { Supply, today, WeekPlan } from '../core/water-models';
import { BarChart } from '../shared/bar-chart';
import { ConfirmService } from '../shared/confirm';
import { Card, Heading } from '../shared/presentation';
import { SignIn } from '../shared/sign-in';
import { Tab, Tabs } from '../shared/tabs';
import { SeasonCrop, SeasonHistory } from './season-history/season-history';

interface Crop {
  id: number;
  name: string;
  code: string | null;
  seasonDays: number | null;
  plantingMonths: string | null;
}
interface Check {
  name: string;
  result: string;
  reason: string;
  source: string;
}
interface Planting {
  publicId: string;
  cropId: number;
  plantedOn: string;
  status: string;
}
interface Season {
  status: string;
  volumeBasis: string | null;
  climateSource: string | null;
  demoData: boolean | null;
  notes: string[];
  months: {
    month: string;
    seasonDays: number;
    lowM3: number;
    typicalM3: number;
    highM3: number;
    declaredDeliveriesM3: number;
    deliveriesWithUnknownVolume: number;
  }[];
}

const MISSING: Record<string, string> = {
  storageReading: 'Enter the level of your basin.',
  newStorageReading: 'The last level is more than 7 days old. Enter a new one.',
  waterPlan: 'Save a weekly plan first.',
  efficiencyFraction: 'Set the irrigation efficiency of the plot, then calculate the plan again.',
};

/** 2026-12-30 → Wed 30 */
const dayName = (date: string) =>
  new Date(date + 'T00:00:00Z').toLocaleDateString('en-GB', {
    weekday: 'short',
    day: 'numeric',
    timeZone: 'UTC',
  });

/** One plot, from its crop to its water: MS1 (plot), MS3 (crop), MS4 (plans and seasons) and MS5 (supply). */
@Component({
  imports: [
    Card,
    Heading,
    SignIn,
    Tabs,
    BarChart,
    FormsModule,
    RouterLink,
    DatePipe,
    DecimalPipe,
    TitleCasePipe,
    SeasonHistory,
  ],
  templateUrl: './season.html',
  styleUrl: './season.css',
})
export class SeasonPage {
  readonly budgetOnly = location.pathname === '/water-budget';
  readonly account = account;
  private readonly http = inject(HttpClient);
  private readonly confirm = inject(ConfirmService);
  private readonly router = inject(Router);
  private readonly query = toSignal(inject(ActivatedRoute).queryParamMap);

  /** The open tab is part of the address (?tab=supply): a refresh or a shared link shows the same section. */
  readonly tabs = computed<Tab[]>(() => [
    ...(this.budgetOnly
      ? []
      : [{ id: 'weekly', label: 'Weekly Plans', count: this.plans().length || null }]),
    { id: 'supply', label: 'Water Supply' },
    { id: 'scenarios', label: 'Seasonal Scenarios' },
    ...(this.budgetOnly ? [] : [{ id: 'saved', label: 'Saved Estimates' }]),
  ]);
  readonly tab = computed(() => {
    const asked = this.query()?.get('tab');
    return this.tabs().some((tab) => tab.id === asked) ? asked! : this.tabs()[0].id;
  });
  /** The part of the plot that is being edited, under the plot selector. */
  readonly editing = signal<'' | 'crop' | 'irrigation'>('');
  /** Without an active planting, the crop form is what the farmer needs first. */
  readonly showCrop = computed(
    () => this.editing() === 'crop' || (!this.budgetOnly && this.loaded() && !this.active()),
  );
  /** The plantings of the selected plot are known. */
  readonly loaded = signal(false);
  readonly monthName = monthName;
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
  readonly plot = computed(() => this.plots().find((plot) => plot.id === this.plotId()));
  readonly active = computed(() =>
    this.plantings().find((planting) => planting.status === 'ACTIVE'),
  );
  /** What the seasonal history needs to calculate a new estimate. */
  readonly seasonCrop = computed<SeasonCrop | null>(() => {
    const planting = this.active();
    const crop = this.crops().find((item) => item.id === planting?.cropId);
    return planting && crop?.seasonDays
      ? {
          plantingId: planting.publicId,
          cropName: crop.name,
          firstDay: planting.plantedOn,
          days: crop.seasonDays,
        }
      : null;
  });
  readonly closedPlantings = computed(() =>
    this.plantings()
      .filter((row) => row.status !== 'ACTIVE')
      .map((row) => row.publicId),
  );
  readonly today = today();
  cropId = 0;
  plantedOn = this.today;
  startDate = this.today;
  efficiency: number | null = null;
  months = 3;
  source = {
    name: '',
    hasStorage: true,
    capacityM3: null as number | null,
    levelM3: null as number | null,
  };
  level: number | null = null;
  turn = { date: this.today, volume: null as number | null };
  received: Record<string, number | null> = {};

  constructor() {
    if (token())
      void this.run('Loading', async () => {
        const [plots, crops] = await Promise.all([
          loadPlots(this.http),
          this.get<Crop[]>('/api/ms3/api/v1/crops'),
        ]);
        this.crops.set(crops.filter((crop) => crop.code)); // Only these have a season, so a daily Kc
        const requested = Number(new URLSearchParams(location.search).get('cropId'));
        this.cropId = this.crops().find((c) => c.id === requested)?.id ?? this.crops()[0]?.id ?? 0;
        this.plots.set(plots);
        if (plots.length) await this.open(chosenPlot(plots));
        if (requested === this.cropId) this.editing.set('crop'); // From Crop Advisor: show the check, planted or not.
      });
  }

  async run(name: string, work: () => Promise<void>): Promise<void> {
    if (this.busy()) return;
    this.busy.set(name);
    this.error.set('');
    this.message.set('');
    try {
      await work();
    } catch (error) {
      this.error.set(problem(error));
    } finally {
      this.busy.set('');
    }
  }

  private get<T>(url: string): Promise<T> {
    return firstValueFrom(this.http.get<T>(url));
  }
  private send<T>(method: string, url: string, body?: unknown): Promise<T> {
    return firstValueFrom(this.http.request<T>(method, url, { body }));
  }

  choose(id: string): void {
    void this.run('Loading', () => this.open(id));
  }

  openTab(tab: string): void {
    void this.router.navigate([], {
      queryParams: { tab },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  edit(part: 'crop' | 'irrigation'): void {
    this.editing.update((open) => (open === part ? '' : part));
  }

  readonly planGroups = computed(() =>
    (this.plan()?.days ?? []).map((day) => ({ label: dayName(day.date) })),
  );
  readonly planSeries = computed(() => {
    const plan = this.plan();
    const gross = plan?.totals.grossM3 != null;
    return [
      {
        name: gross ? 'Water to apply' : 'Crop use',
        color: 'var(--chart-typical)',
        values: (plan?.days ?? []).map((day) => (gross ? day.grossM3 : day.cropUseM3)),
      },
    ];
  });
  readonly planRain = computed(() => {
    const days = this.plan()?.days ?? [];
    return days.some((day) => day.rainMm == null)
      ? null
      : days.reduce((sum, day) => sum + day.rainMm!, 0);
  });
  readonly seasonGroups = computed(() =>
    (this.season()?.months ?? []).map((month) => ({
      label: monthName(month.month),
      note: month.seasonDays + ' crop days',
    })),
  );
  readonly seasonSeries = computed(() => {
    const months = this.season()?.months ?? [];
    return [
      { name: 'Low', color: SCENARIO_COLORS.LOW, values: months.map((month) => month.lowM3) },
      {
        name: 'Typical',
        color: SCENARIO_COLORS.TYPICAL,
        values: months.map((month) => month.typicalM3),
      },
      { name: 'High', color: SCENARIO_COLORS.HIGH, values: months.map((month) => month.highM3) },
    ];
  });

  private async open(id: string): Promise<void> {
    selectPlot(id);
    this.plotId.set(id);
    this.loaded.set(false);
    this.editing.set('');
    this.efficiency = efficiencyPercent(this.plot());
    this.source = { name: '', hasStorage: true, capacityM3: null, levelM3: null };
    this.level = null;
    this.received = {};
    this.turn = { date: this.today, volume: null };
    this.plans.set([]);
    this.versions.set([]);
    this.days = 7;
    this.startDate = this.today;
    this.checks.set([]);
    this.plantings.set([]);
    this.plan.set(null);
    this.supply.set(null);
    this.season.set(null);
    const [plantings, plans] = await Promise.all([
      this.get<Planting[]>(`/api/ms3/api/v1/plantings?plotId=${id}`),
      this.get<WeekPlan[]>(`/api/ms4/api/v1/water-estimates/week?plotId=${id}`),
    ]);
    this.plantings.set(plantings);
    this.loaded.set(true);
    this.plans.set(plans.filter((p) => p.plantingId === this.active()?.publicId));
    this.selectWeek(this.plans()[0]?.planId ?? '');
    await this.loadSupply();
  }

  /** A farm without a source is normal: the page then shows the form. */
  private async loadSupply(): Promise<void> {
    try {
      this.supply.set(
        await this.get<Supply>(`/api/ms5/api/v1/water-supply-status?farmId=${this.plot()!.farmId}`),
      );
    } catch (error) {
      if ((error as { status?: number }).status !== 404) throw error;
      this.supply.set(null);
    }
  }

  setEfficiency(): void {
    void this.run('Saving', async () => {
      const saved = await saveEfficiency(this.http, this.plotId(), this.efficiency!);
      this.plots.update((plots) => plots.map((plot) => (plot.id === saved.id ? saved : plot)));
      this.efficiency = efficiencyPercent(saved);
      this.editing.set('');
      this.message.set('Efficiency saved. The irrigation method and the flow did not change.');
    });
  }

  assess(): void {
    void this.run('Checking', async () => {
      const answer = await this.send<{ checks: Check[] }>(
        'POST',
        '/api/ms3/api/v1/crop-assessments',
        { plotId: this.plotId(), cropId: this.cropId, plantingDate: this.plantedOn },
      );
      this.checks.set(answer.checks);
    });
  }

  plant(): void {
    void this.run('Saving', async () => {
      await this.send('POST', '/api/ms3/api/v1/plantings', {
        plotId: this.plotId(),
        cropId: this.cropId,
        plantedOn: this.plantedOn,
      });
      await this.open(this.plotId());
      this.message.set('Planting registered.');
    });
  }

  async close(status: 'HARVESTED' | 'ABANDONED'): Promise<void> {
    if (
      !(await this.confirm.ask({
        title: 'Close this planting?',
        text: 'It cannot be opened again. Your saved plans and estimates stay readable.',
        action: status === 'HARVESTED' ? 'Mark as harvested' : 'Mark as abandoned',
        danger: true,
      }))
    )
      return;
    void this.run('Saving', async () => {
      await this.send('PATCH', `/api/ms3/api/v1/plantings/${this.active()!.publicId}/status`, {
        status,
      });
      await this.open(this.plotId());
    });
  }

  selectWeek(id: string): void {
    const saved = this.plans().find((p) => p.planId === id) ?? null;
    this.plan.set(saved);
    this.versions.set([]);
    this.startDate = saved?.days[0]?.date ?? this.today;
    this.days = saved?.days.length ?? 7;
  }

  async week(): Promise<void> {
    if (!this.validLength() || !this.active() || !this.startDate) return;
    const date = this.startDate;
    const current = this.plans().find((p) => p.days[0]?.date === date);
    if (
      current &&
      !(await this.confirm.ask({
        title: 'Recalculate this plan?',
        text:
          'The plan starting ' +
          date +
          ' is calculated with the latest forecast and saved as a new revision. Older revisions are kept.',
        action: 'Recalculate',
      }))
    )
      return;
    void this.run('Planning', async () => {
      const plan = current
        ? await this.send<WeekPlan>('PUT', this.endpoint + '/' + current.planId, {
            days: this.days,
          })
        : await this.send<WeekPlan>('POST', this.endpoint, {
            plantingId: this.active()!.publicId,
            startDate: date,
            days: this.days,
          });
      this.plans.update((rows) => [plan, ...rows.filter((row) => row.planId !== plan.planId)]);
      this.selectWeek(plan.planId);
      this.message.set(
        'Revision ' +
          plan.revision +
          ' saved. The water supply and the journal follow in a moment.',
      );
      await this.refreshSupply();
    });
  }

  history(plan: WeekPlan): void {
    void this.run('Loading history', async () => {
      this.versions.set(
        await this.get<WeekPlan[]>(this.endpoint + '/' + plan.planId + '/revisions'),
      );
    });
  }

  async removeWeek(plan: WeekPlan): Promise<void> {
    if (
      !(await this.confirm.ask({
        title: 'Delete this plan?',
        text:
          'The plan starting ' + plan.days[0].date + ' is removed. Recorded irrigation is kept.',
        action: 'Delete plan',
        danger: true,
      }))
    )
      return;
    void this.run('Deleting', async () => {
      await this.send('DELETE', this.endpoint + '/' + plan.planId);
      this.plans.update((rows) => rows.filter((row) => row.planId !== plan.planId));
      this.selectWeek(this.plans()[0]?.planId ?? '');
      this.message.set('Plan deleted.');
      await this.refreshSupply();
    });
  }

  private async refreshSupply(): Promise<void> {
    await new Promise((done) => setTimeout(done, 1200));
    try {
      await this.loadSupply();
    } catch {
      this.supply.set(null);
      this.error.set('Your plan was saved, but the water supply could not be refreshed.');
    }
  }

  addSource(): void {
    void this.run('Saving', async () => {
      const { name, hasStorage, capacityM3, levelM3 } = this.source;
      await this.send('POST', '/api/ms5/api/v1/water-sources', {
        farmId: this.plot()!.farmId,
        name,
        type: hasStorage ? 'BASIN' : 'CANAL',
        region: 'Tunisia',
        hasStorage,
        capacityM3: hasStorage ? capacityM3 : null,
        currentLevelM3: hasStorage ? levelM3 : null,
      });
      await this.loadSupply();
    });
  }

  read(): void {
    void this.run('Saving', async () => {
      await this.send('POST', '/api/ms5/api/v1/storage-readings', {
        farmId: this.plot()!.farmId,
        volumeM3: this.level,
      });
      this.level = null;
      await this.loadSupply();
    });
  }

  addTurn(): void {
    void this.run('Saving', async () => {
      await this.send('POST', '/api/ms5/api/v1/water-deliveries', {
        farmId: this.plot()!.farmId,
        expectedDate: this.turn.date,
        expectedVolumeM3: this.turn.volume,
      });
      await this.loadSupply();
    });
  }

  /** The field shows the expected volume first. An empty field means that the volume is unknown. */
  confirmTurn(id: string, expected?: number): void {
    void this.run('Saving', async () => {
      await this.send('PATCH', `/api/ms5/api/v1/water-deliveries/${id}/received`, {
        receivedDate: this.today,
        volumeM3: id in this.received ? this.received[id] : (expected ?? null),
      });
      await this.loadSupply();
    });
  }

  async removeTurn(id: string): Promise<void> {
    if (
      !(await this.confirm.ask({
        title: 'Delete this delivery?',
        text: 'It is removed from the water supply.',
        action: 'Delete delivery',
        danger: true,
      }))
    )
      return;
    void this.run('Saving', async () => {
      await this.send('DELETE', `/api/ms5/api/v1/water-deliveries/${id}`);
      await this.loadSupply();
    });
  }

  loadSeason(): void {
    void this.run('Reading ten past years', async () => {
      this.season.set(
        await this.get<Season>(
          `/api/ms5/api/v1/seasonal-water-budget?plantingId=${this.active()!.publicId}&months=${this.months}`,
        ),
      );
    });
  }

  cropName(id: number): string {
    return this.crops().find((crop) => crop.id === id)?.name ?? 'Crop ' + id;
  }
  missing(key: string): string {
    return MISSING[key] ?? key;
  }
}
