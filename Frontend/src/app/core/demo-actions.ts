import { Injectable, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { type CropName, SAMPLE_DAY } from './demo-model';
import { DemoStore } from './demo-store';

type Value = string | number | null;
type Values = Record<string, Value>;
export interface DialogField {
  name: string; label: string; value?: Value; type?: 'number' | 'date' | 'select';
  options?: ReadonlyArray<{ value: string; label: string }>;
  min?: number; max?: number; optional?: boolean;
}
export interface DialogSpec {
  title: string; note?: string; fields: DialogField[]; submit: string; save: (values: Values) => void;
}
const text = (values: Values, name: string) => String(values[name] ?? '').trim();
const options = (items: string[]) => items.map(value => ({ value, label: value }));
const positive = Number.MIN_VALUE;

@Injectable({ providedIn: 'root' })
export class DemoActions {
  private readonly store = inject(DemoStore);
  private readonly router = inject(Router);
  private readonly active = signal<DialogSpec | null>(null);
  readonly dialog = this.active.asReadonly();

  dismiss(): void { this.active.set(null); }

  farm(edit = false): void {
    const current = edit ? this.store.farm() : undefined;
    this.active.set({ title: current ? 'Edit farm' : 'Add a farm', submit: 'Save', fields: [
      { name: 'name', label: 'Farm name', value: current?.name },
      { name: 'gov', label: 'Governorate', value: current?.gov },
      { name: 'loc', label: 'Locality', value: current?.loc },
    ], save: value => {
      this.store.saveFarm({ name: text(value, 'name'), gov: text(value, 'gov'), loc: text(value, 'loc') }, current?.id);
      this.store.notify('Farm saved locally');
    } });
  }

  plot(edit = false): void {
    const current = edit ? this.store.plot() : undefined;
    if (!this.store.farm()) return;
    this.active.set({ title: current ? 'Edit plot' : 'Add a plot', submit: 'Save', fields: [
      { name: 'name', label: 'Plot name', value: current?.name },
      { name: 'area', label: 'Area (m²)', value: current?.area, type: 'number', min: positive },
      { name: 'latitude', label: 'Latitude', value: current?.latitude, type: 'number', min: -90, max: 90 },
      { name: 'longitude', label: 'Longitude', value: current?.longitude, type: 'number', min: -180, max: 180 },
      { name: 'method', label: 'Irrigation method', value: current?.method ?? 'Drip', type: 'select',
        options: options(['Drip', 'Sprinkler', 'Surface', 'Unknown']) },
      { name: 'efficiency', label: 'Efficiency (%) · optional', value: current?.efficiency,
        type: 'number', min: positive, max: 100, optional: true },
    ], save: value => {
      this.store.savePlot({ name: text(value, 'name'), area: Number(value['area']), latitude: Number(value['latitude']),
        longitude: Number(value['longitude']), method: text(value, 'method'),
        efficiency: value['efficiency'] == null ? null : Number(value['efficiency']) }, current?.id);
      this.store.notify('Plot saved locally');
    } });
  }

  planting(crop: CropName): void {
    const plot = this.store.plot();
    if (!plot) return;
    const same = plot.crop === crop;
    this.active.set({
      title: same ? 'Edit ' + crop + ' planting' : 'Plant ' + crop,
      note: same ? 'Update the planting date for ' + plot.name + '.' :
        plot.crop ? 'This will replace ' + plot.crop + ' as the active crop on ' + plot.name + '.' : 'Register this crop on ' + plot.name + '.',
      submit: same ? 'Save planting' : 'Register planting',
      fields: [{ name: 'day', label: 'Planting date', value: same ? plot.planted ?? SAMPLE_DAY : SAMPLE_DAY, type: 'date' }],
      save: value => {
        this.store.plant(plot.id, crop, text(value, 'day'));
        this.store.notify('Demonstration planting saved');
        void this.router.navigate(['/water-planner']);
      },
    });
  }

  source(): void {
    const farm = this.store.farm();
    if (!farm) return;
    this.active.set({ title: 'Add water source', submit: 'Save', fields: [
      { name: 'name', label: 'Source name' },
      { name: 'volume', label: 'Seasonal volume (m³)', type: 'number', min: positive },
    ], save: value => {
      this.store.addSource(farm.id, text(value, 'name'), Number(value['volume']));
      this.store.notify('Demonstration source added');
    } });
  }

  irrigation(onSave?: () => void): void {
    const plot = this.store.plot();
    if (!plot) return;
    this.active.set({ title: 'Log irrigation', submit: 'Save record', fields: [
      { name: 'plot', label: 'Plot', type: 'select', value: plot.id,
        options: this.store.plots().map(p => ({ value: p.id, label: p.name })) },
      { name: 'day', label: 'Irrigation date', value: SAMPLE_DAY, type: 'date' },
      { name: 'volume', label: 'Applied volume', type: 'number', min: positive },
      { name: 'unit', label: 'Volume unit', type: 'select', value: 'm3',
        options: [{ value: 'm3', label: 'Cubic metres (m³)' }, { value: 'l', label: 'Litres' }] },
    ], save: value => {
      this.store.addIrrigation(text(value, 'plot'), text(value, 'day'), Number(value['volume']) / (value['unit'] === 'l' ? 1000 : 1));
      this.store.notify('Demonstration irrigation recorded');
      onSave?.();
    } });
  }

  reset(empty: boolean): void {
    this.active.set({ title: empty ? 'Start a fresh workspace?' : 'Restore sample data?',
      note: empty ? 'This clears local demo edits so you can create your first farm. You can restore Ahmed’s example in Settings.'
        : 'This replaces local demo edits with Ahmed’s original farm, plots and journal.',
      fields: [], submit: empty ? 'Start setup' : 'Restore sample', save: () => {
        this.store.reset(empty);
        if (!empty) this.store.notify('Demo restored');
        void this.router.navigate(['/overview']);
      },
    });
  }
}
