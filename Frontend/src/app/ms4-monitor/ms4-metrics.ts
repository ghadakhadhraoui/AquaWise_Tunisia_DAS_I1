import type { ActuatorMetric } from '../monitoring/monitoring.models';

/**
 * The MS4 metrics the inspector samples. Each was confirmed in GET /actuator/metrics before
 * being selected. Memory is restricted to the heap (tag area:heap): summing heap and non-heap
 * pools would mix pools whose maximum is undefined and give a misleading total.
 */
export const MS4_METRICS = [
  { key: 'cpu', name: 'process.cpu.usage', tag: null, label: 'Process CPU' },
  { key: 'heapUsed', name: 'jvm.memory.used', tag: 'area:heap', label: 'Heap used' },
  { key: 'heapMax', name: 'jvm.memory.max', tag: 'area:heap', label: 'Heap max' },
  { key: 'uptime', name: 'process.uptime', tag: null, label: 'Uptime' },
  { key: 'threads', name: 'jvm.threads.live', tag: null, label: 'Live threads' },
  { key: 'http', name: 'http.server.requests', tag: null, label: 'HTTP requests' },
] as const;

export type Ms4MetricKey = (typeof MS4_METRICS)[number]['key'];

/** MS4's real business endpoint. Its traffic is shown separately from monitoring traffic. */
export const PREVIEW_URI = '/api/v1/water-estimates/preview';

/** Number of samples kept in memory per chart: 120 samples = 10 minutes at a 5 s interval. */
export const HISTORY_LIMIT = 120;

export const MS4_BASE = '/api/ms4';

export function metricUrl(name: string, tag: string | null = null): string {
  const query = tag ? `?tag=${encodeURIComponent(tag)}` : '';
  return `${MS4_BASE}/actuator/metrics/${encodeURIComponent(name)}${query}`;
}

/** Returns one statistic of a metric, or null when it is absent or not a finite number. */
export function measurement(
  metric: ActuatorMetric | null | undefined,
  statistic = 'VALUE',
): number | null {
  const value = metric?.measurements?.find((m) => m.statistic === statistic)?.value;
  return typeof value === 'number' && Number.isFinite(value) ? value : null;
}

/** A memory maximum of -1 means "undefined" in the JVM; treat it as missing. */
export function nonNegative(value: number | null): number | null {
  return value !== null && value >= 0 ? value : null;
}

export type MetricSupport = 'supported' | 'unsupported' | 'unknown';

export function metricSupport(names: readonly string[] | null, name: string): MetricSupport {
  if (!names) return 'unknown';
  return names.includes(name) ? 'supported' : 'unsupported';
}

/** True if the http.server.requests metric already lists the given uri tag value. */
export function hasUriTag(metric: ActuatorMetric | null | undefined, uri: string): boolean {
  return (
    metric?.availableTags?.some((tag) => tag.tag === 'uri' && tag.values.includes(uri)) ?? false
  );
}

/**
 * One poll of MS4. Values are null when the metric could not be read in this poll.
 * A null becomes a gap in the charts, never a zero.
 */
export interface Ms4Sample {
  readonly t: number;
  readonly cpu: number | null;
  readonly heapUsed: number | null;
  readonly heapMax: number | null;
  readonly uptime: number | null;
  readonly threads: number | null;
  readonly httpCount: number | null;
  readonly httpTotalTime: number | null;
}

export interface TrafficPoint {
  readonly t: number;
  /** Requests per second between the previous sample and this one. */
  readonly requestRate: number | null;
  /** Mean duration of the requests completed in that interval, in milliseconds. */
  readonly intervalLatencyMs: number | null;
}

/**
 * http.server.requests is a cumulative counter, so a rate needs two consecutive samples.
 * No rate is produced for the first sample, after a gap, or after a restart (counter reset).
 */
export function deriveTraffic(previous: Ms4Sample | undefined, current: Ms4Sample): TrafficPoint {
  const none: TrafficPoint = { t: current.t, requestRate: null, intervalLatencyMs: null };
  if (!previous || previous.httpCount === null || current.httpCount === null) return none;
  const seconds = (current.t - previous.t) / 1000;
  const requests = current.httpCount - previous.httpCount;
  const restarted =
    requests < 0 ||
    (previous.uptime !== null && current.uptime !== null && current.uptime < previous.uptime);
  if (seconds <= 0 || restarted) return none;

  let intervalLatencyMs: number | null = null;
  if (requests > 0 && previous.httpTotalTime !== null && current.httpTotalTime !== null) {
    intervalLatencyMs = ((current.httpTotalTime - previous.httpTotalTime) / requests) * 1000;
  }
  return { t: current.t, requestRate: requests / seconds, intervalLatencyMs };
}

export function deriveTrafficSeries(samples: readonly Ms4Sample[]): TrafficPoint[] {
  return samples.map((sample, index) => deriveTraffic(samples[index - 1], sample));
}

/** Appends and drops the oldest entries so the history never exceeds `limit`. */
export function appendBounded<T>(list: readonly T[], item: T, limit: number): T[] {
  const next = [...list, item];
  return next.length > limit ? next.slice(next.length - limit) : next;
}
