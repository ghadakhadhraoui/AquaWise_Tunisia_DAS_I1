import { DestroyRef, Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import {
  ACTUATOR_ACCEPT,
  applyResult,
  displayData,
  emptyEndpoint,
  freshness,
  markLoading,
  requestJson,
} from '../monitoring/http-client';
import { MonitoringSettings } from '../monitoring/monitoring-settings';
import type {
  ActuatorHealth,
  ActuatorInfo,
  ActuatorMetric,
  ActuatorMetricNames,
  EndpointState,
  FetchResult,
} from '../monitoring/monitoring.models';
import { Poller } from '../monitoring/poller';
import { TIMEOUTS } from '../monitoring/services.config';
import {
  HISTORY_LIMIT,
  MS4_BASE,
  MS4_METRICS,
  Ms4MetricKey,
  Ms4Sample,
  PREVIEW_URI,
  appendBounded,
  deriveTrafficSeries,
  hasUriTag,
  measurement,
  metricSupport,
  metricUrl,
  nonNegative,
} from './ms4-metrics';

type MetricStates = Readonly<Record<Ms4MetricKey, EndpointState<ActuatorMetric>>>;

/** One entry of the raw JSON inspector. */
export interface InspectorEndpoint {
  readonly id: string;
  readonly label: string;
  /** Path on the MS4 service itself. */
  readonly backendPath: string;
  readonly state: EndpointState<unknown>;
}

const backendPath = (url: string) => url.replace(MS4_BASE, '');

/**
 * State for the MS4 Service Inspector: Actuator health, info, the metric catalogue and the
 * sampled metric history. Provided by the Ms4Monitor component and stopped with it.
 */
@Injectable()
export class Ms4MonitorStore {
  private readonly settings = inject(MonitoringSettings);

  readonly healthUrl = `${MS4_BASE}/actuator/health`;
  readonly infoUrl = `${MS4_BASE}/actuator/info`;
  readonly metricsUrl = `${MS4_BASE}/actuator/metrics`;
  readonly previewUri = PREVIEW_URI;
  readonly historyLimit = HISTORY_LIMIT;

  readonly health = signal<EndpointState<ActuatorHealth>>(emptyEndpoint());
  readonly info = signal<EndpointState<ActuatorInfo>>(emptyEndpoint());
  readonly metricNames = signal<EndpointState<ActuatorMetricNames>>(emptyEndpoint());
  readonly metrics = signal<MetricStates>(
    Object.fromEntries(MS4_METRICS.map((m) => [m.key, emptyEndpoint()])) as MetricStates,
  );
  /** http.server.requests restricted to the business preview endpoint. */
  readonly previewTraffic = signal<EndpointState<ActuatorMetric>>(emptyEndpoint());
  readonly history = signal<Ms4Sample[]>([]);
  readonly polling = signal(false);

  /** Metric explorer: any metric picked from the catalogue. */
  readonly explorerName = signal<string | null>(null);
  readonly explorer = signal<EndpointState<ActuatorMetric>>(emptyEndpoint());

  readonly healthFreshness = computed(() => freshness(this.health()));
  readonly names = computed(() => displayData(this.metricNames())?.names ?? null);
  readonly traffic = computed(() => deriveTrafficSeries(this.history()));
  readonly latestSample = computed(() => this.history().at(-1) ?? null);

  /** Whether MS4 has recorded at least one call to its business endpoint since start-up. */
  readonly previewTracked = computed(() =>
    hasUriTag(this.metrics().http.lastSuccess?.data, PREVIEW_URI),
  );

  readonly inspectorEndpoints = computed<InspectorEndpoint[]>(() => {
    const metrics = this.metrics();
    const entries: InspectorEndpoint[] = [
      { id: 'health', label: 'Health', backendPath: '/actuator/health', state: this.health() },
      { id: 'info', label: 'Info', backendPath: '/actuator/info', state: this.info() },
      {
        id: 'metrics',
        label: 'Metric names',
        backendPath: '/actuator/metrics',
        state: this.metricNames(),
      },
      ...MS4_METRICS.map((m) => ({
        id: m.key,
        label: m.name + (m.tag ? ` (${m.tag})` : ''),
        backendPath: backendPath(metricUrl(m.name, m.tag)),
        state: metrics[m.key],
      })),
    ];
    if (this.previewTraffic().latest) {
      entries.push({
        id: 'preview',
        label: 'http.server.requests (preview API)',
        backendPath: backendPath(metricUrl('http.server.requests', `uri:${PREVIEW_URI}`)),
        state: this.previewTraffic(),
      });
    }
    const explored = this.explorerName();
    if (explored && this.explorer().latest) {
      entries.push({
        id: 'explorer',
        label: `${explored} (explorer)`,
        backendPath: backendPath(metricUrl(explored)),
        state: this.explorer(),
      });
    }
    return entries;
  });

  private explorerController: AbortController | null = null;

  private readonly poller = new Poller(
    (signal) => this.cycle(signal),
    () => this.settings.intervalMs(),
    () => this.settings.autoRefresh(),
  );

  constructor() {
    const unsubscribe = this.settings.onRefreshRequested(() => void this.poller.run());
    effect(() => {
      this.settings.intervalMs();
      this.settings.autoRefresh();
      untracked(() => this.poller.reschedule());
    });
    inject(DestroyRef).onDestroy(() => {
      unsubscribe();
      this.poller.stop();
      this.explorerController?.abort();
    });
    void this.poller.run();
  }

  refresh(): Promise<void> {
    return this.poller.run();
  }

  /** Reads one metric chosen in the catalogue. Only one explorer request runs at a time. */
  async inspectMetric(name: string): Promise<void> {
    this.explorerController?.abort();
    const controller = new AbortController();
    this.explorerController = controller;
    if (this.explorerName() !== name) {
      this.explorerName.set(name);
      this.explorer.set(emptyEndpoint());
    }
    this.explorer.update(markLoading);
    const result = await this.readMetric(metricUrl(name), controller.signal);
    if (this.explorerName() === name) this.explorer.update((state) => applyResult(state, result));
  }

  private readMetric(url: string, signal: AbortSignal): Promise<FetchResult<ActuatorMetric>> {
    return requestJson<ActuatorMetric>(url, {
      accept: ACTUATOR_ACCEPT,
      timeoutMs: TIMEOUTS.actuator,
      signal,
    });
  }

  private async cycle(signal: AbortSignal): Promise<void> {
    this.polling.set(true);
    const startedAt = Date.now();
    const options = { accept: ACTUATOR_ACCEPT, timeoutMs: TIMEOUTS.actuator, signal };
    // Metrics absent from the last known catalogue are not requested at all.
    const knownNames = this.names();
    const trackPreview = this.previewTracked();

    this.health.update(markLoading);
    this.info.update(markLoading);
    this.metricNames.update(markLoading);

    const metricRequests = MS4_METRICS.map(async (definition) => {
      if (metricSupport(knownNames, definition.name) === 'unsupported') return null;
      this.metrics.update((all) => ({
        ...all,
        [definition.key]: markLoading(all[definition.key]),
      }));
      const result = await this.readMetric(metricUrl(definition.name, definition.tag), signal);
      this.metrics.update((all) => ({
        ...all,
        [definition.key]: applyResult(all[definition.key], result),
      }));
      return [definition.key, result] as const;
    });

    const [health, info, names, preview, ...metricResults] = await Promise.all([
      requestJson<ActuatorHealth>(this.healthUrl, { ...options, acceptErrorStatusBody: true }),
      requestJson<ActuatorInfo>(this.infoUrl, options),
      requestJson<ActuatorMetricNames>(this.metricsUrl, options),
      trackPreview
        ? this.readMetric(metricUrl('http.server.requests', `uri:${PREVIEW_URI}`), signal)
        : Promise.resolve(null),
      ...metricRequests,
    ]);

    if (signal.aborted) return;
    this.health.update((state) => applyResult(state, health));
    this.info.update((state) => applyResult(state, info));
    this.metricNames.update((state) => applyResult(state, names));
    if (preview) this.previewTraffic.update((state) => applyResult(state, preview));

    // Build the sample from THIS poll only. A failed read is recorded as null (a gap).
    const current = new Map(
      metricResults
        .filter((entry) => entry !== null)
        .map(([key, r]) => [key, r.ok ? r.data : null]),
    );
    const sample: Ms4Sample = {
      t: startedAt,
      cpu: measurement(current.get('cpu')),
      heapUsed: nonNegative(measurement(current.get('heapUsed'))),
      heapMax: nonNegative(measurement(current.get('heapMax'))),
      uptime: measurement(current.get('uptime')),
      threads: measurement(current.get('threads')),
      httpCount: measurement(current.get('http'), 'COUNT'),
      httpTotalTime: measurement(current.get('http'), 'TOTAL_TIME'),
    };
    this.history.update((history) => appendBounded(history, sample, HISTORY_LIMIT));
    this.polling.set(false);
  }
}
