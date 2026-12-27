import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { formatClock } from '../../monitoring/format';
import { freshness } from '../../monitoring/http-client';
import { JsonViewer } from '../../monitoring/json-viewer/json-viewer';
import { MS4_METRICS, metricUrl } from '../ms4-metrics';
import { Ms4MonitorStore } from '../ms4-monitor.store';

/** Lists every metric name MS4 exposes and lets the user read any one of them on demand. */
@Component({
  selector: 'app-ms4-metric-catalog',
  imports: [JsonViewer],
  templateUrl: './ms4-metric-catalog.html',
  styleUrl: './ms4-metric-catalog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Ms4MetricCatalog {
  readonly store = inject(Ms4MonitorStore);
  readonly filter = signal('');
  readonly formatClock = formatClock;

  private readonly charted = new Set<string>(MS4_METRICS.map((m) => m.name));

  readonly freshness = computed(() => freshness(this.store.metricNames()));

  readonly filtered = computed(() => {
    const query = this.filter().trim().toLowerCase();
    const names = [...(this.store.names() ?? [])].sort();
    return query ? names.filter((name) => name.includes(query)) : names;
  });

  readonly explored = computed(() => this.store.explorer().lastSuccess?.data ?? null);

  readonly explorerPath = computed(() => {
    const name = this.store.explorerName();
    return name ? metricUrl(name).replace('/api/ms4', '') : '';
  });

  isCharted(name: string): boolean {
    return this.charted.has(name);
  }

  inspect(name: string): void {
    void this.store.inspectMetric(name);
  }
}
