/** Answers of the weekly plans (MS4) and of the water supply (MS5), used by more than one page. A null is unknown. */
export interface WeekPlan {
  planId: string;
  revision: number;
  plantingId: string;
  demoData: boolean;
  inputs: { weatherProvider: string; weatherStale: boolean };
  days: {
    date: string;
    et0Mm: number;
    kc: number;
    rainMm: number | null;
    cropUseM3: number;
    grossM3: number | null;
  }[];
  totals: { cropUseM3: number; grossM3: number | null };
}

export interface Cover {
  lastCoveredDate: string | null;
  firstUncoveredDate: string | null;
}

export interface Delivery {
  id: string;
  expectedDate: string;
  expectedVolumeM3?: number;
  receivedDate?: string;
  receivedVolumeM3?: number;
  volumeKind?: string;
  status: string;
  daysLate: number;
}

export interface Supply {
  source: { id: number; name: string; hasStorage: boolean; capacityM3: number | null };
  deliveries: Delivery[];
  latestReading: { volumeM3: number; readAt: string } | null;
  storageProjection: {
    status: string;
    confirmedOnly: Cover | null;
    withExpected: Cover | null;
    missing: string[];
  } | null;
  plannedDemandContext: { from: string; to: string; grossM3: number | null } | null;
  notes: string[];
}

/** Today in Tunisia, as 2026-12-30. */
export function today(): string {
  return new Date().toLocaleDateString('sv-SE', { timeZone: 'Africa/Tunis' });
}
