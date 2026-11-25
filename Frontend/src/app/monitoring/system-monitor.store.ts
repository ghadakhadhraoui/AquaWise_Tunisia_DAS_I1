import { DestroyRef, Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { findGateway, parseRegistry, registrationFor } from './eureka-registry';
import {
  ACTUATOR_ACCEPT,
  applyResult,
  emptyEndpoint,
  freshness,
  markLoading,
  requestJson,
  requestText,
} from './http-client';
import { MonitoringSettings } from './monitoring-settings';
import type {
  ActuatorHealth,
  EndpointState,
  EurekaRegistryResponse,
  Freshness,
  MonitoredService,
  RegisteredInstance,
  ServiceRegistration,
} from './monitoring.models';
import { Poller } from './poller';
import { EUREKA_SERVER, MONITORED_SERVICES, TIMEOUTS } from './services.config';

/** Everything the UI needs to know about one service, derived from three independent signals. */
export interface ServiceView {
  readonly service: MonitoredService;
  /** HTTP reachability: GET /hello answered 200 text/plain. */
  readonly hello: EndpointState<string>;
  readonly helloFreshness: Freshness;
  /** Actuator health: GET /actuator/health answered a health document. */
  readonly health: EndpointState<ActuatorHealth>;
  readonly healthFreshness: Freshness;
  /** Eureka registration: the service appears in the registry. */
  readonly registration: ServiceRegistration;
}

export interface SystemSummary {
  readonly configured: number;
  readonly reachable: number;
  readonly unreachable: number;
  readonly pending: number;
  readonly healthUp: number;
  /** Null when the registry could not be read in the latest cycle. */
  readonly registered: number | null;
  readonly eureka: Freshness;
}

type EndpointMap<T> = Readonly<Record<number, EndpointState<T>>>;

function initialMap<T>(): EndpointMap<T> {
  return Object.fromEntries(MONITORED_SERVICES.map((service) => [service.id, emptyEndpoint<T>()]));
}

/**
 * Polls the six /hello endpoints, the six /actuator/health endpoints and the Eureka registry.
 * Provided by the dashboard component, so its timers stop when the dashboard is destroyed.
 */
@Injectable()
export class SystemMonitorStore {
  private readonly settings = inject(MonitoringSettings);

  readonly services = MONITORED_SERVICES;
  readonly eurekaServer = EUREKA_SERVER;

  readonly hello = signal<EndpointMap<string>>(initialMap());
  readonly health = signal<EndpointMap<ActuatorHealth>>(initialMap());
  readonly registry = signal<EndpointState<EurekaRegistryResponse>>(emptyEndpoint());
  readonly refreshing = signal(false);
  readonly lastCycleAt = signal<number | null>(null);
  /** Last cycle in which at least one endpoint answered successfully. */
  readonly lastSuccessfulRefreshAt = signal<number | null>(null);

  readonly registryFreshness = computed(() => freshness(this.registry()));

  /** Instances from the last successful registry read; null if it was never read. */
  readonly registryInstances = computed<RegisteredInstance[] | null>(() => {
    const data = this.registry().lastSuccess?.data;
    return data ? parseRegistry(data) : null;
  });

  readonly serviceViews = computed<ServiceView[]>(() => {
    const hello = this.hello();
    const health = this.health();
    const instances = this.registryInstances();
    const stale = this.registryFreshness() === 'stale';
    return this.services.map((service) => ({
      service,
      hello: hello[service.id],
      helloFreshness: freshness(hello[service.id]),
      health: health[service.id],
      healthFreshness: freshness(health[service.id]),
      registration: registrationFor(service.eurekaAppName, instances, stale),
    }));
  });

  readonly summary = computed<SystemSummary>(() => {
    const views = this.serviceViews();
    const eureka = this.registryFreshness();
    return {
      configured: views.length,
      reachable: views.filter((v) => v.helloFreshness === 'current').length,
      unreachable: views.filter(
        (v) => v.helloFreshness === 'stale' || v.helloFreshness === 'failed',
      ).length,
      pending: views.filter((v) => v.helloFreshness === 'pending').length,
      healthUp: views.filter(
        (v) => v.healthFreshness === 'current' && v.health.latest?.data?.status === 'UP',
      ).length,
      registered:
        eureka === 'current'
          ? views.filter((v) => v.registration.state === 'registered').length
          : null,
      eureka,
    };
  });

  /** Registered applications that are not one of the six configured services. */
  readonly otherRegisteredApps = computed(() => {
    const known = new Set(this.services.map((s) => s.eurekaAppName));
    return (this.registryInstances() ?? []).filter((instance) => !known.has(instance.appName));
  });

  /** A gateway is shown as running only if one is really registered in the latest registry read. */
  readonly gateway = computed(() =>
    this.registryFreshness() === 'current' ? findGateway(this.registryInstances()) : null,
  );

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
    });
    void this.poller.run();
  }

  refresh(): Promise<void> {
    return this.poller.run();
  }

  private async cycle(signal: AbortSignal): Promise<void> {
    this.refreshing.set(true);
    this.hello.update((map) => this.mapAll(map, markLoading));
    this.health.update((map) => this.mapAll(map, markLoading));
    this.registry.update(markLoading);

    let anySuccess = false;

    const helloChecks = this.services.map(async (service) => {
      const result = await requestText(service.helloUrl, {
        accept: 'text/plain',
        timeoutMs: TIMEOUTS.hello,
        signal,
      });
      anySuccess ||= result.ok;
      this.hello.update((map) => ({ ...map, [service.id]: applyResult(map[service.id], result) }));
    });

    const healthChecks = this.services.map(async (service) => {
      const result = await requestJson<ActuatorHealth>(service.healthUrl, {
        accept: ACTUATOR_ACCEPT,
        timeoutMs: TIMEOUTS.actuator,
        acceptErrorStatusBody: true,
        signal,
      });
      anySuccess ||= result.ok;
      this.health.update((map) => ({ ...map, [service.id]: applyResult(map[service.id], result) }));
    });

    const registryCheck = (async () => {
      const result = await requestJson<EurekaRegistryResponse>(EUREKA_SERVER.registryUrl, {
        accept: 'application/json', // without it Eureka answers XML
        timeoutMs: TIMEOUTS.registry,
        signal,
      });
      anySuccess ||= result.ok;
      this.registry.update((state) => applyResult(state, result));
    })();

    await Promise.all([...helloChecks, ...healthChecks, registryCheck]);

    if (signal.aborted) return;
    const finishedAt = Date.now();
    this.lastCycleAt.set(finishedAt);
    if (anySuccess) this.lastSuccessfulRefreshAt.set(finishedAt);
    this.refreshing.set(false);
  }

  private mapAll<T>(
    map: EndpointMap<T>,
    fn: (state: EndpointState<T>) => EndpointState<T>,
  ): EndpointMap<T> {
    return Object.fromEntries(Object.entries(map).map(([id, state]) => [id, fn(state)]));
  }
}
