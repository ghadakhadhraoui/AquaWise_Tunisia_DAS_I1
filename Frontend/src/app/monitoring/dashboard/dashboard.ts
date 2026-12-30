import { ConnectionTest } from '../connection-test';
import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Ms4Monitor } from '../../ms4-monitor/ms4-monitor';
import { ArchitectureDiagram } from '../architecture-diagram/architecture-diagram';
import { formatClock } from '../format';
import { MonitoringSettings } from '../monitoring-settings';
import { ServiceCard } from '../service-card/service-card';
import { badgeClass, freshnessTone } from '../status-labels';
import { SystemMonitorStore } from '../system-monitor.store';

/** Page shell: header controls, system overview, service cards, architecture and MS4 inspector. */
@Component({
  selector: 'app-dashboard',
  imports: [ConnectionTest, ServiceCard, ArchitectureDiagram, Ms4Monitor, RouterLink],
  providers: [SystemMonitorStore],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Dashboard {
  readonly store = inject(SystemMonitorStore);
  readonly settings = inject(MonitoringSettings);

  readonly formatClock = formatClock;
  readonly badgeClass = badgeClass;
  readonly freshnessTone = freshnessTone;

  readonly eurekaLabel = computed(() => {
    switch (this.store.registryFreshness()) {
      case 'current':
        return 'Available';
      case 'pending':
        return 'Checking';
      case 'stale':
        return 'Unavailable (stale data)';
      default:
        return 'Unavailable';
    }
  });

  readonly sections = [
    { id: 'overview', label: 'Overview' },
    { id: 'services', label: 'Services' },
    { id: 'architecture', label: 'Architecture' },
    { id: 'ms4-inspector', label: 'MS4 Inspector' },
  ] as const;

  refreshNow(): void {
    this.settings.requestRefresh();
  }

  toggleAutoRefresh(): void {
    this.settings.autoRefresh.update((on) => !on);
  }

  setInterval(value: string): void {
    this.settings.intervalMs.set(Number(value));
  }
}
