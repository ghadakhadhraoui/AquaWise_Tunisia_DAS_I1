import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import {
  formatBytes,
  formatClock,
  formatCount,
  formatDuration,
  formatFractionAsPercent,
  formatMilliseconds,
  formatPercent,
  formatRate,
} from '../../monitoring/format';
import { freshness } from '../../monitoring/http-client';
import { LineChart, type ChartPoint } from '../../monitoring/line-chart/line-chart';
import { MonitoringSettings } from '../../monitoring/monitoring-settings';
import type { Freshness } from '../../monitoring/monitoring.models';
import {
  MS4_METRICS,
  type MetricSupport,
  type Ms4MetricKey,
  measurement,
  metricSupport,
  nonNegative,
} from '../ms4-metrics';
import { Ms4MonitorStore } from '../ms4-monitor.store';

/** A metric value ready for display, with its provenance. */
export interface MetricReading {
  readonly value: number | null;
  readonly freshness: Freshness;
  readonly support: MetricSupport;
  readonly fetchedAt: number | null;
  readonly error: string | null;
}

/** Metric tiles and live charts built only from real Actuator samples. */
@Component({
  selector: 'app-ms4-metrics-panel',
  imports: [LineChart, NgTemplateOutlet],
  templateUrl: './ms4-metrics-panel.html',
  styleUrl: './ms4-metrics-panel.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Ms4MetricsPanel {
  readonly store = inject(Ms4MonitorStore);
  readonly settings = inject(MonitoringSettings);

  // Formatters handed to the charts and the template.
  readonly percent = (v: number) => formatPercent(v);
  readonly bytes = (v: number) => formatBytes(v);
  readonly count = (v: number) => formatCount(v);
  readonly rate = (v: number) => formatRate(v);
  readonly formatFractionAsPercent = formatFractionAsPercent;
  readonly formatBytes = formatBytes;
  readonly formatDuration = formatDuration;
  readonly formatCount = formatCount;
  readonly formatMilliseconds = formatMilliseconds;
  readonly formatClock = formatClock;

  readonly cpu = computed(() => this.read('cpu'));
  readonly heapUsed = computed(() => this.read('heapUsed'));
  readonly heapMax = computed(() => this.read('heapMax'));
  readonly uptime = computed(() => this.read('uptime'));
  readonly threads = computed(() => this.read('threads'));
  readonly httpCount = computed(() => this.read('http', 'COUNT'));
  readonly httpTotalTime = computed(() => this.read('http', 'TOTAL_TIME'));
  readonly httpMax = computed(() => this.read('http', 'MAX'));

  /** Cumulative mean = TOTAL_TIME / COUNT, converted from seconds to milliseconds. */
  readonly httpMeanMs = computed(() => {
    const count = this.httpCount().value;
    const total = this.httpTotalTime().value;
    return count && total !== null ? (total / count) * 1000 : null;
  });

  readonly heapPercent = computed(() => {
    const used = this.heapUsed().value;
    const max = this.heapMax().value;
    return used !== null && max ? (used / max) * 100 : null;
  });

  readonly preview = computed(() => {
    const state = this.store.previewTraffic();
    const data = state.lastSuccess?.data;
    const count = measurement(data, 'COUNT');
    const total = measurement(data, 'TOTAL_TIME');
    return {
      tracked: this.store.previewTracked(),
      freshness: freshness(state),
      count,
      meanMs: count && total !== null ? (total / count) * 1000 : null,
    };
  });

  readonly cpuPoints = computed<ChartPoint[]>(() =>
    this.store.history().map((s) => ({ t: s.t, v: s.cpu === null ? null : s.cpu * 100 })),
  );
  readonly heapPoints = computed<ChartPoint[]>(() =>
    this.store.history().map((s) => ({ t: s.t, v: s.heapUsed })),
  );
  readonly threadPoints = computed<ChartPoint[]>(() =>
    this.store.history().map((s) => ({ t: s.t, v: s.threads })),
  );
  readonly ratePoints = computed<ChartPoint[]>(() =>
    this.store.traffic().map((p) => ({ t: p.t, v: p.requestRate })),
  );

  readonly latestIntervalLatency = computed(
    () => this.store.traffic().at(-1)?.intervalLatencyMs ?? null,
  );

  readonly windowMinutes = computed(
    () => (this.store.historyLimit * this.settings.intervalMs()) / 60000,
  );

  private read(key: Ms4MetricKey, statistic = 'VALUE'): MetricReading {
    const state = this.store.metrics()[key];
    const definition = MS4_METRICS.find((m) => m.key === key)!;
    let value = measurement(state.lastSuccess?.data, statistic);
    if (key === 'heapMax' || key === 'heapUsed') value = nonNegative(value);
    return {
      value,
      freshness: freshness(state),
      support: metricSupport(this.store.names(), definition.name),
      fetchedAt: state.lastSuccess?.fetchedAt ?? null,
      error: state.latest && !state.latest.ok ? state.latest.error : null,
    };
  }
}
