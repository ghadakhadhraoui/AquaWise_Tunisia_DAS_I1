export const SAMPLE_DAY = '2026-06-15';
export const WEEK_ET0 = [6, 6.3, 5.8, 6.6, 6.2, 5.9, 6.4] as const;
export const WEEK_RAIN = [0, 0, 1, 0, 0, 0, 0] as const;

export const CROPS = {
  Tomato: { kc: 1.15, stage: 'Mid-season', type: 'Vegetable', fit: 'Suitable',
    why: 'Warm days and well-drained loam match this sample plot.' },
  Olive: { kc: 0.7, stage: 'Mid-season', type: 'Tree', fit: 'Suitable',
    why: 'The dry summer pattern suits an established olive orchard.' },
  Potato: { kc: 1.1, stage: 'Mid-season', type: 'Vegetable', fit: 'Review timing',
    why: 'Warm summer days may exceed the preferred planting window.' },
} as const;

export type CropName = keyof typeof CROPS;
export const CROP_NAMES = Object.keys(CROPS) as CropName[];
export type AreaUnit = 'm²' | 'ha';

export interface WaterSource { id: string; name: string; volume: number }
export interface Farm { id: string; name: string; gov: string; loc: string; sources: WaterSource[]; openingUse: number }
export interface Plot {
  id: string;
  farmId: string;
  name: string;
  area: number;
  latitude: number;
  longitude: number;
  method: string;
  efficiency: number | null;
  crop: CropName | null;
  planted: string | null;
}
export interface Estimate { etc: number; net: number; gross: number | null }
export interface DailyEstimate extends Estimate { day: string; et0: number; kc: number }
export interface Plan {
  id: string;
  plotId: string;
  crop: CropName;
  start: string;
  days: DailyEstimate[];
  total: number | null;
  area: number;
  efficiency: number | null;
}
export interface Irrigation {
  id: string;
  plotId: string;
  day: string;
  volume: number;
  estimateAtEntry: number | null;
}
export interface DemoState {
  name: string;
  unit: AreaUnit;
  alerts: boolean;
  defaultFarmId: string;
  farmId: string;
  plotId: string;
  farms: Farm[];
  plots: Plot[];
  logs: Irrigation[];
  plans: Plan[];
}

export function estimate(area: number, et0: number, kc: number, efficiency: number | null): Estimate | null {
  if (![area, et0, kc].every(Number.isFinite) || area <= 0 || et0 < 0 || kc < 0) return null;
  const etc = et0 * kc;
  const net = etc * area / 1000;
  const gross = efficiency !== null && efficiency > 0 && efficiency <= 100 ? net / (efficiency / 100) : null;
  if (![etc, net].every(Number.isFinite) || (gross !== null && !Number.isFinite(gross))) return null;
  return { etc, net, gross };
}

export function addDay(day: string, offset: number): string {
  return new Date(Date.parse(day) + offset * 86_400_000).toISOString().slice(0, 10);
}

export function daily(plot: Plot | undefined, day: string): DailyEstimate | null {
  if (!plot?.crop) return null;
  const index = Math.round((Date.parse(day) - Date.parse(SAMPLE_DAY)) / 86_400_000);
  const et0 = WEEK_ET0[((index % 7) + 7) % 7];
  const kc = CROPS[plot.crop].kc;
  const result = estimate(plot.area, et0, kc, plot.efficiency);
  return result ? { ...result, day, et0, kc } : null;
}

export function periodDays(plot: Plot | undefined, start: string, length: number): DailyEstimate[] {
  if (!plot?.crop || !/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(start) || !Number.isFinite(Date.parse(start))) return [];
  const days = Array.from({ length }, (_, i) => daily(plot, addDay(start, i)));
  return days.every((day): day is DailyEstimate => day !== null) ? days : [];
}

export function totalGross(days: DailyEstimate[]): number | null {
  return days.length && days.every(day => day.gross !== null)
    ? days.reduce((sum, day) => sum + (day.gross ?? 0), 0) : null;
}

export function sampleWorkspace(): DemoState {
  const plot: Plot = {
    id: 'p1', farmId: 'f1', name: 'Plot P1', area: 5000, latitude: 36.45, longitude: 10.73,
    method: 'Drip', efficiency: 90, crop: 'Tomato', planted: '2026-04-10',
  };
  return {
    name: 'Ahmed', unit: 'm²', alerts: true, defaultFarmId: 'f1', farmId: 'f1', plotId: 'p1',
    farms: [{ id: 'f1', name: 'Olive Valley Farm', gov: 'Nabeul', loc: 'Cap Bon',
      sources: [{ id: 's1', name: 'Seasonal allocation', volume: 10000 }], openingUse: 3100 }],
    plots: [plot], plans: [],
    logs: [36, 32, 32].map((volume, i) => {
      const day = addDay(SAMPLE_DAY, -(i + 1));
      return { id: 'l' + i, plotId: plot.id, day, volume, estimateAtEntry: daily(plot, day)?.gross ?? null };
    }),
  };
}

export function format(value: number | null | undefined, digits = 2): string {
  return value == null ? 'Unavailable' : value.toLocaleString('en-GB', { maximumFractionDigits: digits });
}
export function volume(value: number | null | undefined, digits = 2): string {
  return value == null ? 'Unavailable' : format(value, digits) + ' m³';
}
export function displayDate(day: string, options: Intl.DateTimeFormatOptions = { day: 'numeric', month: 'short' }): string {
  return new Date(day + 'T12:00:00Z').toLocaleDateString('en-GB', { ...options, timeZone: 'UTC' });
}
