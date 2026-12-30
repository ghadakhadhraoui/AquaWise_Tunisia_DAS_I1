import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

export type IrrigationMethod = 'DRIP' | 'SPRINKLER' | 'SURFACE' | 'OTHER';

export interface Plot { irrigationMethod?: IrrigationMethod | null; flowLps?: number | null; id: string; farmId: string; name: string; areaM2: number; efficiencyFraction: number | null; archived: boolean }

/** The plots of the signed-in farmer, from MS1. */
export function chosenPlot(plots: {id:string}[]): string {
  return plots.find(p => p.id === sessionStorage.getItem('selectedPlot'))?.id ?? plots[0]?.id ?? '';
}
export function selectPlot(id: string) { sessionStorage.setItem('selectedPlot',id); }

export async function loadPlots(http: HttpClient): Promise<Plot[]> {
  const farms = await firstValueFrom(http.get<{ id: string }[]>('/api/ms1/api/v1/farms'));
  const plots = await Promise.all(farms.map(farm => firstValueFrom(http.get<Plot[]>(`/api/ms1/api/v1/farms/${farm.id}/plots`))));
  return plots.flat().filter(plot => !plot.archived);
}

export function problem(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) return error instanceof Error ? error.message : String(error);
  if (error.status === 401) return 'Session expired. Sign in again.';
  return error.error?.detail ?? error.error?.message ?? (error.status === 403 ? 'A farmer account and your own plot are required.'
    : error.status === 503 || error.status === 504 ? 'A service is not available. Wait a moment, then try again.' : `Request failed (HTTP ${error.status}).`);
}
