import type { FetchResult, Freshness, RegistrationState } from './monitoring.models';

export type Tone = 'ok' | 'warn' | 'bad' | 'neutral' | 'info';

export function badgeClass(tone: Tone): string {
  return `badge badge--${tone}`;
}

/** Actuator health status (UP, DOWN, OUT_OF_SERVICE, UNKNOWN or custom) to a colour. */
export function healthTone(status: string | null | undefined): Tone {
  switch (status) {
    case 'UP':
      return 'ok';
    case 'DOWN':
    case 'OUT_OF_SERVICE':
      return 'bad';
    case undefined:
    case null:
    case 'UNKNOWN':
      return 'neutral';
    default:
      return 'warn';
  }
}

export function freshnessTone(value: Freshness): Tone {
  return value === 'current'
    ? 'ok'
    : value === 'stale'
      ? 'warn'
      : value === 'failed'
        ? 'bad'
        : 'neutral';
}

export const REGISTRATION_LABELS: Readonly<Record<RegistrationState, string>> = {
  registered: 'Registered · UP',
  'registered-not-up': 'Registered · not UP',
  'not-registered': 'Not registered',
  unknown: 'Registry unavailable',
};

export function registrationTone(state: RegistrationState): Tone {
  return state === 'registered'
    ? 'ok'
    : state === 'registered-not-up'
      ? 'warn'
      : state === 'not-registered'
        ? 'bad'
        : 'neutral';
}

/** One-line description of a failed attempt, for cards and tooltips. */
export function describeFailure(result: FetchResult<unknown> | null): string {
  if (!result) return 'Not checked yet';
  return result.error ?? (result.status !== null ? `HTTP ${result.status}` : 'Unknown error');
}
