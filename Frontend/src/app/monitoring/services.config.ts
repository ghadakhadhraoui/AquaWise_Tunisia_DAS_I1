import type { MonitoredService } from './monitoring.models';

/**
 * The six team services. Names and the /api/msN/hello URLs are unchanged from the original page.
 *
 * DEVELOPMENT ONLY: every URL below goes through the `ng serve` proxy (proxy.conf.json), which
 * forwards to each service's own port. The final application must call the team's API Gateway
 * instead; this direct proxying is not available in a production build.
 */
const definitions = [
  ['Farm & Plot Management', 'Farm & Plot', 'ms1-farm-plot'],
  ['Agro-Environment', 'Agro-Environment', 'ms2-agro-environment'],
  ['Crop Suitability & Seasons', 'Crop Suitability', 'ms3-crop-suitability'],
  ['Water Demand Estimates', 'Water Demand', 'ms4-water-demand'],
  ['Seasonal Water Budget & Supply', 'Water Budget', 'ms5-water-budget'],
  ['Irrigation Journal & Analytics', 'Irrigation Journal', 'ms6-irrigation-journal'],
] as const;

export const MONITORED_SERVICES: readonly MonitoredService[] = definitions.map(
  ([name, shortName, applicationName], index) => {
    const id = index + 1;
    return {
      id,
      code: `MS${id}`,
      name,
      shortName,
      port: 8080 + id,
      eurekaAppName: applicationName.toUpperCase(),
      helloUrl: `/api/ms${id}/hello`,
      healthUrl: `/api/ms${id}/actuator/health`,
      hasInspector: id === 4,
    };
  },
);

export const EUREKA_SERVER = {
  port: 8761,
  /** Proxied to http://127.0.0.1:8761/eureka/apps (read-only registry listing). */
  registryUrl: '/api/eureka/apps',
  consoleUrl: 'http://localhost:8761/',
} as const;

/** Request timeouts in milliseconds. The hello timeout matches the original page (3 s). */
export const TIMEOUTS = {
  hello: 3000,
  actuator: 4000,
  registry: 4000,
} as const;

export const POLLING_INTERVAL_OPTIONS: readonly number[] = [2000, 5000, 10000, 30000];
export const DEFAULT_POLLING_INTERVAL = 5000;
