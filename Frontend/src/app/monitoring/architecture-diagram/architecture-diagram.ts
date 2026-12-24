import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';
import { formatClock, formatDateTime } from '../format';
import { JsonViewer } from '../json-viewer/json-viewer';
import type {
  EndpointState,
  EurekaRegistryResponse,
  Freshness,
  RegisteredInstance,
} from '../monitoring.models';
import {
  REGISTRATION_LABELS,
  badgeClass,
  freshnessTone,
  healthTone,
  registrationTone,
} from '../status-labels';
import type { ServiceView } from '../system-monitor.store';

type NodeId = 'angular' | 'proxy' | 'gateway' | 'eureka' | `ms${number}`;

const SERVICE_X = 560;
const SERVICE_W = 210;
const SERVICE_H = 54;
const GATEWAY_OUT = { x: 396, y: 367 };
const EUREKA_IN = { x: 830, y: 226 };

/**
 * Interactive SVG map of the running system, drawn from live data:
 * solid lines = HTTP requests through the Gateway; dashed lines = Eureka registration
 * and heartbeats. Business requests never travel through Eureka.
 */
@Component({
  selector: 'app-architecture-diagram',
  imports: [JsonViewer],
  templateUrl: './architecture-diagram.html',
  styleUrl: './architecture-diagram.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ArchitectureDiagram {
  readonly views = input.required<readonly ServiceView[]>();
  readonly registry = input.required<EndpointState<EurekaRegistryResponse>>();
  readonly registryFreshness = input.required<Freshness>();
  readonly gateway = input<RegisteredInstance | null>(null);
  readonly otherApps = input<readonly RegisteredInstance[]>([]);
  readonly eurekaConsoleUrl = input.required<string>();

  readonly selected = signal<NodeId>('eureka');
  readonly showRegistryJson = signal(false);

  readonly badgeClass = badgeClass;
  readonly healthTone = healthTone;
  readonly freshnessTone = freshnessTone;
  readonly registrationTone = registrationTone;
  readonly registrationLabels = REGISTRATION_LABELS;
  readonly formatClock = formatClock;
  readonly formatDateTime = formatDateTime;
  readonly serviceX = SERVICE_X;
  readonly serviceW = SERVICE_W;
  readonly serviceH = SERVICE_H;

  readonly nodes = computed(() =>
    this.views().map((view, index) => {
      const y = 48 + index * 68;
      const cy = y + SERVICE_H / 2;
      const id: NodeId = `ms${view.service.id}`;
      return {
        id,
        view,
        y,
        reachable: view.helloFreshness === 'current',
        httpPath: `M${GATEWAY_OUT.x},${GATEWAY_OUT.y} C478,${GATEWAY_OUT.y} 478,${cy} ${SERVICE_X},${cy}`,
        registrationPath: `M${SERVICE_X + SERVICE_W},${cy} C800,${cy} 800,${EUREKA_IN.y} ${EUREKA_IN.x},${EUREKA_IN.y}`,
      };
    }),
  );

  readonly selectedNode = computed(
    () => this.nodes().find((n) => n.id === this.selected()) ?? null,
  );

  readonly registeredCount = computed(
    () => this.views().filter((v) => v.registration.state === 'registered').length,
  );

  select(id: NodeId): void {
    this.selected.set(id);
  }

  onKey(event: KeyboardEvent, id: NodeId): void {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      this.select(id);
    }
  }

  nodeStatus(reachable: boolean, freshness: Freshness): string {
    if (freshness === 'pending') return 'checking';
    return reachable ? 'reachable' : 'unreachable';
  }
}
