import { HttpClient, HttpEventType, HttpResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { lastValueFrom, tap } from 'rxjs';

export type LeafStatus = 'CLASSIFIED' | 'UNCERTAIN' | 'UNSUPPORTED_CROP' | 'MODEL_UNAVAILABLE';
export interface Candidate {
  label: string;
  /** Raw output of the model, from 0 to 1. It is not the probability of a disease. */
  modelScore: number;
}
/** One saved check of MS6. The photo itself is never saved. */
export interface LeafCheck {
  id: string;
  cropCode: string;
  createdAt: string;
  status: LeafStatus;
  message: string;
  greenPercent: number | null;
  yellowPercent: number | null;
  brownPercent: number | null;
  experimental: boolean | null;
  reason: string | null;
  candidateLabel: string | null;
  modelScore: number | null;
  modelThreshold: number | null;
  alternatives: Candidate[] | null;
  modelName: string;
  modelVersion: string;
}

/** The crops that the experimental model knows. The Python service checks the crop again. */
export const SUGGESTION_CROPS: readonly string[] = ['TOMATO', 'BELL_PEPPER'];

export function cropName(code: string): string {
  const text = code.replaceAll('_', ' ').toLowerCase();
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/** Why there is no suggestion, and what the farmer can do. */
export function whyNoSuggestion(check: LeafCheck): string {
  if (check.status === 'MODEL_UNAVAILABLE')
    return 'The suggestion is not available now. The colours were measured and saved.';
  if (check.status === 'UNSUPPORTED_CROP')
    return `The model does not know ${cropName(check.cropCode).toLowerCase()}. It knows tomato and bell pepper.`;
  switch (check.reason) {
    case 'OTHER_CROP':
      return 'The photo looks more like another crop. Check the crop that you selected.';
    case 'TOO_LITTLE_PLANT':
      return 'The photo shows too little leaf. Take a close photo of one leaf in daylight.';
    case 'UNUSABLE_PHOTO':
      return 'The photo is too small or too narrow. Take a new photo of the whole leaf.';
    default:
      return 'The photo does not match one class clearly enough.';
  }
}

@Injectable({ providedIn: 'root' })
export class LeafApi {
  private readonly http = inject(HttpClient);
  private readonly url = '/api/ms6/api/v1/leaf-checks';

  /** "sent" is called when the whole photo has left the browser. */
  async check(
    photo: File,
    plotId: string,
    cropCode: string,
    suggestion: boolean,
    sent: () => void,
  ): Promise<LeafCheck> {
    const body = new FormData();
    body.append('file', photo);
    body.append('plotId', plotId);
    body.append('cropCode', cropCode);
    if (suggestion) body.append('laboratory', 'true');
    const last = await lastValueFrom(
      this.http.post<LeafCheck>(this.url, body, { observe: 'events', reportProgress: true }).pipe(
        tap((event) => {
          if (event.type === HttpEventType.UploadProgress && event.loaded === event.total) sent();
        }),
      ),
    );
    return (last as HttpResponse<LeafCheck>).body!;
  }

  /** The last 20 checks of one plot, newest first. */
  history(plotId: string): Promise<LeafCheck[]> {
    return lastValueFrom(this.http.get<LeafCheck[]>(this.url, { params: { plotId } }));
  }
}
