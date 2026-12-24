import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { map, timeout } from 'rxjs';

export const PREVIEW_PATH = '/api/ms4/api/v1/water-estimates/preview';
export interface PreviewInputs { et0: number; kc: number; areaM2: number; efficiencyPercent: number }
export interface PreviewResponse { etcMm: number; cropUseM3: number; grossM3: number }

@Injectable({ providedIn: 'root' })
export class WaterApi {
  private readonly http = inject(HttpClient);

  preview(input: PreviewInputs) {
    const params = new HttpParams({ fromObject: {
      et0: input.et0, kc: input.kc, areaM2: input.areaM2,
      efficiency: input.efficiencyPercent / 100,
    } });
    return this.http.get<PreviewResponse>(PREVIEW_PATH, { params }).pipe(
      timeout(8000),
      map(result => {
        if (!result || ![result.etcMm, result.cropUseM3, result.grossM3].every(Number.isFinite)) {
          throw new Error('Unexpected water estimate response');
        }
        return result;
      }),
    );
  }
}
