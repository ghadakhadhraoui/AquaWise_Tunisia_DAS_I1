import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** The JSON of MS4 "Seasonal estimate history". Volumes are in m³, depths in mm. A null value means unknown. */
export type Scenario = 'LOW' | 'TYPICAL' | 'HIGH';
export const SCENARIOS: readonly Scenario[] = ['LOW', 'TYPICAL', 'HIGH'];
export const SCENARIO_NAMES: Record<Scenario, string> = { LOW: 'Low', TYPICAL: 'Typical', HIGH: 'High' };
/** Three steps of one hue, because the scenarios are ordered. The values are in styles/tokens.css. */
export const SCENARIO_COLORS: Record<Scenario, string> = {
  LOW: 'var(--chart-low)',
  TYPICAL: 'var(--chart-typical)',
  HIGH: 'var(--chart-high)',
};

export interface SeasonTotals {
  etcMm: number;
  cropUseM3: number;
  grossM3: number | null;
  grossKind: 'SCENARIO' | 'UNKNOWN';
}
export interface SeasonMonth {
  month: string;
  daysInMonth: number;
  seasonDays: number;
  pastMonthEt0Mm: number;
  et0Mm: number;
  meanKc: number;
  etcMm: number;
  cropUseM3: number;
  grossM3: number | null;
}
export interface ScenarioResult {
  scenario: Scenario;
  months: SeasonMonth[];
  totals: SeasonTotals;
}
export interface SavedSeason {
  id: string;
  label: string | null;
  plantingId: string;
  plotId: string;
  farmId: string;
  fromMonth: string;
  months: number;
  methodVersion: string;
  resultKind: string;
  demoData: boolean;
  createdAt: string;
  inputs: {
    cropCode: string;
    cropProfileVersion: number;
    kcSource: string;
    seasonFirstDay: string;
    seasonLastDay: string;
    areaM2: number;
    efficiencyFraction: number | null;
    efficiencyKind: 'DECLARED' | 'UNKNOWN';
    latitude: number;
    longitude: number;
    climateProvider: string;
    climateFromYear: number;
    climateToYear: number;
    climateComputedAt: string;
  };
  scenarios: ScenarioResult[];
  limits: string[];
}
export interface SeasonSummary {
  id: string;
  label: string | null;
  plantingId: string;
  plotId: string;
  cropCode: string;
  fromMonth: string;
  months: number;
  climateFromYear: number;
  climateToYear: number;
  demoData: boolean;
  createdAt: string;
  totals: Record<Scenario, SeasonTotals>;
}
export interface Difference {
  first: number | null;
  second: number | null;
  change: number | null;
  changePercent: number | null;
}
export interface InputChange {
  field: string;
  first: string | null;
  second: string | null;
}
export interface MonthComparison {
  firstMonth: string;
  secondMonth: string;
  changedInputs: InputChange[];
  etcMm: Difference;
  cropUseM3: Difference;
  grossM3: Difference;
}
export interface ScenarioComparison {
  scenario: Scenario;
  months: MonthComparison[];
  etcMm: Difference;
  cropUseM3: Difference;
  grossM3: Difference;
}
export interface SeasonComparison {
  firstId: string;
  secondId: string;
  changedInputs: InputChange[];
  scenarios: ScenarioComparison[];
  monthsOnlyInFirst: string[];
  monthsOnlyInSecond: string[];
  notes: string[];
}
export interface SaveSeason {
  plantingId: string;
  fromMonth: string;
  months: number;
  label: string | null;
}

/** Saved seasonal estimates of MS4, through the Gateway. The token is added by the shared interceptor. */
@Injectable({ providedIn: 'root' })
export class SeasonApi {
  private readonly http = inject(HttpClient);
  private readonly url = '/api/ms4/api/v1/water-estimates/season';

  list(plotId: string): Promise<SeasonSummary[]> {
    return firstValueFrom(this.http.get<SeasonSummary[]>(this.url, { params: { plotId } }));
  }

  get(id: string): Promise<SavedSeason> {
    return firstValueFrom(this.http.get<SavedSeason>(`${this.url}/${id}`));
  }

  /** MS4 answers 201 for a saved estimate and 200 when exactly the same one is already in the history. */
  async save(request: SaveSeason): Promise<{ estimate: SavedSeason; alreadySaved: boolean }> {
    const response = await firstValueFrom(
      this.http.post<SavedSeason>(this.url, request, { observe: 'response' }),
    );
    return { estimate: response.body!, alreadySaved: response.status === 200 };
  }

  compare(first: string, second: string): Promise<SeasonComparison> {
    return firstValueFrom(
      this.http.get<SeasonComparison>(`${this.url}/compare`, { params: { first, second } }),
    );
  }

  async remove(id: string): Promise<void> {
    await firstValueFrom(this.http.delete(`${this.url}/${id}`));
  }
}

const EXPLANATIONS: Record<string, string> = {
  CROP_DATA_REFUSED: 'This planting is closed or has no season data, so it cannot be calculated again.',
  OUTSIDE_SEASON: 'The crop is not in the field in these months.',
  KC_MISSING: 'The crop coefficient is missing for some days.',
  ET0_MISSING: 'The past climate is missing for one or more months.',
  ESTIMATE_NOT_FOUND: 'This estimate is no longer in your history.',
  ESTIMATE_NOT_OWNED: 'This estimate belongs to another farmer.',
  CROP_NOT_OWNED: 'This planting belongs to another farmer.',
  FARM_NOT_OWNED: 'This plot belongs to another farmer.',
  CROP_SERVICE_UNAVAILABLE: 'The crop service does not answer.',
  FARM_SERVICE_UNAVAILABLE: 'The farm service does not answer.',
  CLIMATE_SERVICE_UNAVAILABLE: 'The climate service does not answer.',
};

/** One clear sentence for the farmer. MS4 sends {code, message, missing}; the Gateway sends no body. */
export function seasonProblem(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) return 'Something went wrong. Try again.';
  const body = (error.error ?? {}) as { code?: string; message?: string; missing?: string[] };
  if (error.status === 401) return 'Your session has expired. Sign in again.';
  if (error.status === 0 || error.status === 502 || error.status === 504)
    return 'The server cannot be reached. Try again in a moment.';
  const known = (body.code && EXPLANATIONS[body.code]) || body.message;
  if (error.status === 403)
    return known && body.code !== 'ACCESS_DENIED' ? known : 'A farmer account is required.';
  if (error.status === 503)
    return `${known ?? 'A service does not answer.'} Nothing was saved. Try again in a moment.`;
  const missing = body.missing ?? [];
  const more = missing.length > 3 ? ` and ${missing.length - 3} more` : '';
  const details = missing.length
    ? ` Missing or wrong: ${missing.slice(0, 3).join(', ')}${more}.`
    : '';
  return (known ?? `Request failed (HTTP ${error.status}).`) + details;
}

export const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

/** 2027-01 → Jan 2027. No Date object: a time zone can never move the month. */
export function monthName(month: string): string {
  const [year, number] = month.split('-');
  return `${MONTHS[Number(number) - 1]} ${year}`;
}

/** The months touched by a season of 'days' days, from its first day. Example: 2026-12, 2027-01. */
export function seasonMonths(firstDay: string, days: number): string[] {
  const [year, month, day] = firstDay.split('-').map(Number);
  const last = new Date(Date.UTC(year, month - 1, day + days - 1)).toISOString().slice(0, 7);
  const months: string[] = [];
  for (let i = 0; ; i++) {
    const current = new Date(Date.UTC(year, month - 1 + i, 1)).toISOString().slice(0, 7);
    if (current > last) return months;
    months.push(current);
  }
}
