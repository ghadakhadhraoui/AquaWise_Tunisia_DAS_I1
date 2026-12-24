import type {
  EurekaRegistryResponse,
  RegisteredInstance,
  RegistrationState,
  ServiceRegistration,
} from './monitoring.models';

function asArray<T>(value: T | readonly T[] | undefined | null): readonly T[] {
  if (value === undefined || value === null) return [];
  return Array.isArray(value) ? (value as readonly T[]) : [value as T];
}

function positiveTimestamp(value: number | undefined): number | null {
  return typeof value === 'number' && value > 0 ? value : null;
}

/** Flattens the Eureka registry document into one list of instances. */
export function parseRegistry(response: EurekaRegistryResponse | null): RegisteredInstance[] {
  if (!response?.applications) return [];
  return asArray(response.applications.application).flatMap((application) =>
    asArray(application.instance).map((instance) => {
      const port = Number(instance.port?.$);
      return {
        appName: (instance.app || application.name).toUpperCase(),
        instanceId: instance.instanceId,
        status: instance.status,
        host: instance.hostName,
        ipAddress: instance.ipAddr,
        port: Number.isFinite(port) ? port : null,
        healthCheckUrl: instance.healthCheckUrl ?? null,
        registeredAt: positiveTimestamp(instance.leaseInfo?.registrationTimestamp),
        lastRenewalAt: positiveTimestamp(instance.leaseInfo?.lastRenewalTimestamp),
        renewalIntervalSecs: instance.leaseInfo?.renewalIntervalInSecs ?? null,
        leaseDurationSecs: instance.leaseInfo?.durationInSecs ?? null,
      };
    }),
  );
}

/**
 * What the registry says about one application.
 * When the registry is unreadable the answer is "unknown", never "not registered".
 */
export function registrationFor(
  appName: string,
  instances: readonly RegisteredInstance[] | null,
  stale: boolean,
): ServiceRegistration {
  if (instances === null) return { state: 'unknown', instances: [], stale };
  const matches = instances.filter((instance) => instance.appName === appName.toUpperCase());
  let state: RegistrationState = 'not-registered';
  if (matches.some((instance) => instance.status === 'UP')) state = 'registered';
  else if (matches.length > 0) state = 'registered-not-up';
  return { state, instances: matches, stale };
}

/** True only if an application whose name contains GATEWAY is actually registered. */
export function findGateway(
  instances: readonly RegisteredInstance[] | null,
): RegisteredInstance | null {
  return instances?.find((instance) => instance.appName.includes('GATEWAY')) ?? null;
}
