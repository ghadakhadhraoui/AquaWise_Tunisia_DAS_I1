/**
 * Typed shapes for every response the dashboard reads.
 * Only the fields the dashboard uses are declared; real responses may contain more.
 */

/** How a single HTTP attempt ended. */
export type FetchOutcome =
  | 'ok' // a valid payload with the expected content type was received
  | 'http-error' // the backend answered with an error status (e.g. 404 for an unknown metric)
  | 'proxy-unavailable' // the dev proxy answered 5xx with no body: the backend is not listening
  | 'unexpected-content' // wrong content type, e.g. index.html because no proxy route exists
  | 'invalid-json' // the content type said JSON but the body could not be parsed
  | 'timeout' // no answer within the timeout
  | 'network' // the browser could not reach the dev server at all
  | 'aborted'; // the request was cancelled because the component was destroyed

/** The full record of one request, kept so the raw JSON inspector can show exactly what arrived. */
export interface FetchResult<T> {
  readonly url: string;
  readonly ok: boolean;
  readonly outcome: FetchOutcome;
  readonly data: T | null;
  readonly rawBody: string;
  readonly status: number | null;
  readonly contentType: string | null;
  readonly durationMs: number;
  /** Epoch milliseconds when the attempt finished. */
  readonly fetchedAt: number;
  readonly error: string | null;
}

/**
 * Latest attempt plus last success, stored separately.
 * If the latest attempt failed but an older success exists, the UI shows the old value as STALE
 * instead of presenting it as current.
 */
export interface EndpointState<T> {
  readonly latest: FetchResult<T> | null;
  readonly lastSuccess: FetchResult<T> | null;
  readonly loading: boolean;
}

export type Freshness = 'pending' | 'current' | 'stale' | 'failed';

// ---------------------------------------------------------------------------
// Spring Boot Actuator
// ---------------------------------------------------------------------------

export interface ActuatorHealth {
  readonly status: string;
  readonly groups?: readonly string[];
  readonly components?: Readonly<Record<string, ActuatorHealth>>;
  readonly details?: Readonly<Record<string, unknown>>;
}

/** /actuator/info is free-form: its keys come from application properties. */
export type ActuatorInfo = Readonly<Record<string, unknown>>;

export interface ActuatorMetricNames {
  readonly names: readonly string[];
}

export interface MetricMeasurement {
  readonly statistic: string;
  readonly value: number;
}

export interface MetricAvailableTag {
  readonly tag: string;
  readonly values: readonly string[];
}

export interface ActuatorMetric {
  readonly name: string;
  readonly description?: string;
  readonly baseUnit?: string;
  readonly measurements: readonly MetricMeasurement[];
  readonly availableTags: readonly MetricAvailableTag[];
}

// ---------------------------------------------------------------------------
// Eureka REST registry (GET /eureka/apps with Accept: application/json)
// ---------------------------------------------------------------------------

export interface EurekaPort {
  readonly $: number | string;
  readonly '@enabled': string;
}

export interface EurekaLeaseInfo {
  readonly renewalIntervalInSecs: number;
  readonly durationInSecs: number;
  readonly registrationTimestamp: number;
  readonly lastRenewalTimestamp: number;
  readonly serviceUpTimestamp: number;
}

export interface EurekaInstance {
  readonly instanceId: string;
  readonly app: string;
  readonly hostName: string;
  readonly ipAddr: string;
  readonly status: string;
  readonly port?: EurekaPort;
  readonly healthCheckUrl?: string;
  readonly statusPageUrl?: string;
  readonly leaseInfo?: EurekaLeaseInfo;
}

/** Eureka's JSON codec may emit a single object instead of a one-element array. */
type OneOrMany<T> = T | readonly T[];

export interface EurekaApplication {
  readonly name: string;
  readonly instance: OneOrMany<EurekaInstance>;
}

export interface EurekaRegistryResponse {
  readonly applications: {
    readonly versions__delta?: string;
    readonly apps__hashcode?: string;
    readonly application?: OneOrMany<EurekaApplication>;
  };
}

/** Normalised, display-friendly view of one registered instance. */
export interface RegisteredInstance {
  readonly appName: string;
  readonly instanceId: string;
  readonly status: string;
  readonly host: string;
  readonly ipAddress: string;
  readonly port: number | null;
  readonly healthCheckUrl: string | null;
  readonly registeredAt: number | null;
  readonly lastRenewalAt: number | null;
  readonly renewalIntervalSecs: number | null;
  readonly leaseDurationSecs: number | null;
}

/** What the registry says about one configured service. */
export type RegistrationState =
  | 'registered' // present and status UP
  | 'registered-not-up' // present but DOWN, STARTING, OUT_OF_SERVICE...
  | 'not-registered' // registry answered and the service is absent
  | 'unknown'; // the registry could not be read, so nothing can be claimed

export interface ServiceRegistration {
  readonly state: RegistrationState;
  readonly instances: readonly RegisteredInstance[];
  /** True when the information comes from an older registry response. */
  readonly stale: boolean;
}

// ---------------------------------------------------------------------------
// Configuration
// ---------------------------------------------------------------------------

export interface MonitoredService {
  readonly id: number;
  readonly code: string;
  readonly name: string;
  readonly shortName: string;
  readonly port: number;
  /** spring.application.name upper-cased, as Eureka stores it. */
  readonly eurekaAppName: string;
  readonly helloUrl: string;
  readonly healthUrl: string;
  /** Services that also expose /actuator/info and /actuator/metrics. */
  readonly hasInspector: boolean;
}
