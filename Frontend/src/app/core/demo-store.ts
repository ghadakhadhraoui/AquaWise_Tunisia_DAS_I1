import { Injectable, computed, signal } from '@angular/core';
import { AreaUnit, CropName, DemoState, Farm, Plot, daily, format, periodDays, sampleWorkspace, totalGross } from './demo-model';

const KEY = 'aquawise-v2-angular-demo';

function withFarm(state: DemoState, farmId: string, preferredPlot = ''): DemoState {
  const farm = state.farms.find(f => f.id === farmId) ?? state.farms[0];
  const plots = state.plots.filter(p => p.farmId === farm?.id);
  const plot = plots.find(p => p.id === preferredPlot) ?? plots[0];
  return { ...state, farmId: farm?.id ?? '', plotId: plot?.id ?? '' };
}

function readWorkspace(): DemoState {
  try {
    const raw = localStorage.getItem(KEY);
    if (raw) {
      const state: DemoState = JSON.parse(raw);
      if (Array.isArray(state.farms) && Array.isArray(state.plots) && Array.isArray(state.logs)
          && Array.isArray(state.plans) && typeof state.name === 'string') {
        const requested = state.farms.some(f => f.id === state.defaultFarmId) ? state.defaultFarmId : state.farmId;
        return withFarm(state, requested, requested === state.farmId ? state.plotId : '');
      }
    }
  } catch {
    // The demonstration can run in memory when storage is unavailable.
  }
  return sampleWorkspace();
}

@Injectable({ providedIn: 'root' })
export class DemoStore {
  private readonly data = signal(readWorkspace());
  readonly state = this.data.asReadonly();
  readonly farm = computed(() => this.state().farms.find(f => f.id === this.state().farmId));
  readonly plots = computed(() => this.state().plots.filter(p => p.farmId === this.state().farmId));
  readonly plot = computed(() => this.plots().find(p => p.id === this.state().plotId));
  readonly plans = computed(() => this.state().plans.filter(p => p.plotId === this.state().plotId));
  readonly logs = computed(() => this.state().logs.filter(l => l.plotId === this.state().plotId)
    .sort((a, b) => b.day.localeCompare(a.day)));
  readonly balance = computed(() => {
    const farm = this.farm();
    const ids = new Set(this.plots().map(p => p.id));
    const supply = farm?.sources.reduce((sum, source) => sum + source.volume, 0) ?? 0;
    const used = (farm?.openingUse ?? 0) + this.state().logs
      .filter(item => ids.has(item.plotId)).reduce((sum, item) => sum + item.volume, 0);
    const left = supply - used;
    const percent = supply ? Math.max(0, Math.min(100, left / supply * 100)) : 0;
    return { supply, used, left, percent };
  });
  readonly toast = signal('');
  private timer?: ReturnType<typeof setTimeout>;

  chooseFarm(id: string): void { this.update(state => withFarm(state, id)); }
  choosePlot(id: string): void {
    if (this.plots().some(plot => plot.id === id)) this.update(state => ({ ...state, plotId: id }));
  }

  area(value: number): string {
    return this.state().unit === 'ha' ? format(value / 10000, 3) + ' ha' : format(value) + ' m²';
  }

  saveFarm(fields: Pick<Farm, 'name' | 'gov' | 'loc'>, id?: string): void {
    if (id) {
      this.update(state => ({ ...state, farms: state.farms.map(f => f.id === id ? { ...f, ...fields } : f) }));
      return;
    }
    const farm = { ...fields, id: crypto.randomUUID(), sources: [], openingUse: 0 };
    this.update(state => ({ ...state, farms: [...state.farms, farm], farmId: farm.id, plotId: '' }));
  }

  savePlot(fields: Pick<Plot, 'name' | 'area' | 'latitude' | 'longitude' | 'method' | 'efficiency'>, id?: string): void {
    if (id) {
      this.update(state => ({ ...state, plots: state.plots.map(p => p.id === id ? { ...p, ...fields } : p) }));
      return;
    }
    const farm = this.farm();
    if (!farm) return;
    const plot: Plot = { ...fields, id: crypto.randomUUID(), farmId: farm.id, crop: null, planted: null };
    this.update(state => ({ ...state, plots: [...state.plots, plot], plotId: plot.id }));
  }

  plant(id: string, crop: CropName, day: string): void {
    this.update(state => ({ ...state, plots: state.plots.map(p => p.id === id ? { ...p, crop, planted: day } : p) }));
  }

  savePlan(start: string, length: number): boolean {
    const plot = this.plot();
    const days = periodDays(plot, start, length);
    if (!plot?.crop || days.length !== length || !days.length) return false;
    const plan = { id: crypto.randomUUID(), plotId: plot.id, crop: plot.crop, start,
      days, total: totalGross(days), area: plot.area, efficiency: plot.efficiency };
    this.update(state => ({ ...state, plans: [plan, ...state.plans] }));
    this.notify('Demonstration plan saved');
    return true;
  }

  addSource(farmId: string, name: string, volume: number): void {
    this.update(state => ({ ...state, farms: state.farms.map(f => f.id === farmId ?
      { ...f, sources: [...f.sources, { id: crypto.randomUUID(), name, volume }] } : f) }));
  }

  addIrrigation(plotId: string, day: string, volume: number): void {
    const plot = this.plots().find(p => p.id === plotId);
    if (!plot) return;
    const record = { id: crypto.randomUUID(), plotId, day, volume, estimateAtEntry: daily(plot, day)?.gross ?? null };
    this.update(state => ({ ...state, plotId, logs: [record, ...state.logs] }));
  }

  preferences(values: { name: string; unit: AreaUnit; alerts: boolean; defaultFarmId: string }): void {
    this.update(state => ({ ...state, ...values }));
  }

  reset(empty: boolean): void {
    const seed = sampleWorkspace();
    this.update(() => empty ? { ...seed, name: 'Farmer', farmId: '', plotId: '', defaultFarmId: '',
      farms: [], plots: [], plans: [], logs: [] } : seed);
  }

  notify(message: string): void {
    clearTimeout(this.timer);
    this.toast.set(message);
    this.timer = setTimeout(() => this.toast.set(''), 2800);
  }

  private update(update: (state: DemoState) => DemoState): void {
    this.data.update(update);
    try {
      localStorage.setItem(KEY, JSON.stringify(this.state()));
    } catch {
      // Leave the current in-memory workspace usable.
    }
  }
}
