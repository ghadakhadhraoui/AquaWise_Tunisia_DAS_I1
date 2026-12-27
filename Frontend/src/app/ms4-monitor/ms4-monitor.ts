import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { formatClock, humanizeKey } from '../monitoring/format';
import { freshness } from '../monitoring/http-client';
import { JsonViewer } from '../monitoring/json-viewer/json-viewer';
import { badgeClass, describeFailure, healthTone } from '../monitoring/status-labels';
import { Ms4MetricCatalog } from './ms4-metric-catalog/ms4-metric-catalog';
import { Ms4MetricsPanel } from './ms4-metrics-panel/ms4-metrics-panel';
import { Ms4MonitorStore } from './ms4-monitor.store';

interface InfoEntry {
  readonly key: string;
  readonly label: string;
  readonly value: string;
}

function toText(value: unknown): string {
  if (value === null || value === undefined) return '—';
  return typeof value === 'object' ? JSON.stringify(value) : String(value);
}

/**
 * MS4 Service Inspector: Actuator health, info and metrics of the Water Demand service.
 * It owns its own store, so it keeps working even if it is placed outside the dashboard.
 */
@Component({
  selector: 'app-ms4-monitor',
  imports: [JsonViewer, Ms4MetricsPanel, Ms4MetricCatalog],
  providers: [Ms4MonitorStore],
  templateUrl: './ms4-monitor.html',
  styleUrl: './ms4-monitor.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Ms4Monitor {
  readonly store = inject(Ms4MonitorStore);

  readonly view = signal<'visual' | 'raw'>('visual');
  readonly selectedEndpoint = signal('health');

  readonly badgeClass = badgeClass;
  readonly healthTone = healthTone;
  readonly formatClock = formatClock;
  readonly describeFailure = describeFailure;

  /** Health to display: the latest if it succeeded, otherwise the last success marked stale. */
  readonly health = computed(() => this.store.health().lastSuccess?.data ?? null);
  readonly healthFreshness = this.store.healthFreshness;
  readonly loading = computed(() => this.store.health().loading && !this.store.health().latest);

  readonly infoFreshness = computed(() => freshness(this.store.info()));

  /** Every info.app property, read dynamically from /actuator/info (nothing is hard-coded). */
  readonly appInfo = computed<InfoEntry[]>(() => {
    const app = this.store.info().lastSuccess?.data?.['app'];
    if (!app || typeof app !== 'object') return [];
    return Object.entries(app as Record<string, unknown>).map(([key, value]) => ({
      key,
      label: humanizeKey(key),
      value: toText(value),
    }));
  });

  /** Other info sections (java, os, build, git…) if the service enables them later. */
  readonly otherInfo = computed<InfoEntry[]>(() => {
    const data = this.store.info().lastSuccess?.data ?? {};
    return Object.entries(data)
      .filter(([section]) => section !== 'app')
      .flatMap(([section, value]) =>
        value && typeof value === 'object'
          ? Object.entries(value as Record<string, unknown>).map(([key, inner]) => ({
              key: `${section}.${key}`,
              label: `${humanizeKey(section)} · ${humanizeKey(key)}`,
              value: toText(inner),
            }))
          : [{ key: section, label: humanizeKey(section), value: toText(value) }],
      );
  });

  readonly appTitle = computed(() => this.infoValue('name'));

  readonly selectedInspectorEndpoint = computed(() => {
    const endpoints = this.store.inspectorEndpoints();
    return endpoints.find((e) => e.id === this.selectedEndpoint()) ?? endpoints[0];
  });

  /** Kept from the original component: re-reads MS4 now. */
  loadHealth(): Promise<void> {
    return this.store.refresh();
  }

  infoValue(key: string): string | null {
    return this.appInfo().find((entry) => entry.key === key)?.value ?? null;
  }
}
