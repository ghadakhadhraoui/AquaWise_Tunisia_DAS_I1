/** Display formatting. Every function returns an em dash for a missing value instead of 0. */

const MISSING = '—';

function isNumber(value: number | null | undefined): value is number {
  return typeof value === 'number' && Number.isFinite(value);
}

/** Bytes to binary units (KiB, MiB, GiB), the units the JVM itself uses. */
export function formatBytes(bytes: number | null | undefined): string {
  if (!isNumber(bytes) || bytes < 0) return MISSING;
  const units = ['B', 'KiB', 'MiB', 'GiB', 'TiB'];
  let value = bytes;
  let unit = 0;
  while (value >= 1024 && unit < units.length - 1) {
    value /= 1024;
    unit++;
  }
  const digits = unit === 0 ? 0 : value >= 100 ? 0 : value >= 10 ? 1 : 2;
  return `${value.toFixed(digits)} ${units[unit]}`;
}

/** Micrometer CPU usage is a fraction (0..1) of all available cores. */
export function formatFractionAsPercent(fraction: number | null | undefined): string {
  if (!isNumber(fraction) || fraction < 0) return MISSING;
  return formatPercent(fraction * 100);
}

export function formatPercent(percent: number | null | undefined): string {
  if (!isNumber(percent)) return MISSING;
  const digits = percent < 1 ? 2 : percent < 10 ? 1 : 0;
  return `${percent.toFixed(digits)} %`;
}

/** Seconds to "2 d 4 h", "3 h 12 min", "4 min 05 s" or "42 s". */
export function formatDuration(seconds: number | null | undefined): string {
  if (!isNumber(seconds) || seconds < 0) return MISSING;
  const total = Math.floor(seconds);
  const d = Math.floor(total / 86400);
  const h = Math.floor((total % 86400) / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  if (d > 0) return `${d} d ${h} h`;
  if (h > 0) return `${h} h ${String(m).padStart(2, '0')} min`;
  if (m > 0) return `${m} min ${String(s).padStart(2, '0')} s`;
  return `${s} s`;
}

export function formatMilliseconds(ms: number | null | undefined): string {
  if (!isNumber(ms)) return MISSING;
  return ms < 10
    ? `${ms.toFixed(2)} ms`
    : ms < 100
      ? `${ms.toFixed(1)} ms`
      : `${Math.round(ms)} ms`;
}

export function formatCount(value: number | null | undefined, digits = 0): string {
  if (!isNumber(value)) return MISSING;
  return value.toLocaleString('en-GB', {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits,
  });
}

export function formatRate(perSecond: number | null | undefined): string {
  if (!isNumber(perSecond)) return MISSING;
  return `${perSecond.toFixed(perSecond < 10 ? 2 : 1)} req/s`;
}

/** Epoch milliseconds to local 24-hour clock time, e.g. 14:03:27. */
export function formatClock(epochMs: number | null | undefined): string {
  if (!isNumber(epochMs) || epochMs <= 0) return MISSING;
  return new Date(epochMs).toLocaleTimeString('en-GB', { hour12: false });
}

export function formatDateTime(epochMs: number | null | undefined): string {
  if (!isNumber(epochMs) || epochMs <= 0) return MISSING;
  return new Date(epochMs).toLocaleString('en-GB', { hour12: false });
}

/** "author.name" or "app_version" to "Author name" / "App version". */
export function humanizeKey(key: string): string {
  const spaced = key
    .replace(/([a-z0-9])([A-Z])/g, '$1 $2')
    .replace(/[._-]+/g, ' ')
    .trim()
    .toLowerCase();
  return spaced.charAt(0).toUpperCase() + spaced.slice(1);
}
