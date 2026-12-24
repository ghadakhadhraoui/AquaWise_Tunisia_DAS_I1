import { LowerCasePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { formatClock } from '../format';
import {
  REGISTRATION_LABELS,
  Tone,
  badgeClass,
  describeFailure,
  healthTone,
  registrationTone,
} from '../status-labels';
import type { ServiceView } from '../system-monitor.store';

interface Overall {
  readonly label: string;
  readonly tone: Tone;
}

/** One configured service with its three independent signals: HTTP, Actuator health, Eureka. */
@Component({
  selector: 'app-service-card',
  imports: [LowerCasePipe, RouterLink],
  templateUrl: './service-card.html',
  styleUrl: './service-card.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ServiceCard {
  readonly view = input.required<ServiceView>();

  readonly badgeClass = badgeClass;
  readonly healthTone = healthTone;
  readonly registrationTone = registrationTone;
  readonly registrationLabels = REGISTRATION_LABELS;
  readonly describeFailure = describeFailure;
  readonly formatClock = formatClock;

  readonly overall = computed<Overall>(() => {
    const { helloFreshness, healthFreshness, health } = this.view();
    if (helloFreshness === 'pending' && healthFreshness === 'pending') {
      return { label: 'Checking', tone: 'neutral' };
    }
    const helloOk = helloFreshness === 'current';
    const healthUp = healthFreshness === 'current' && health.latest?.data?.status === 'UP';
    if (helloOk && healthUp) return { label: 'Operational', tone: 'ok' };
    if (!helloOk && healthFreshness !== 'current') return { label: 'Unreachable', tone: 'bad' };
    return { label: 'Partially available', tone: 'warn' };
  });

  readonly lastChecked = computed(() => {
    const { hello, health } = this.view();
    return Math.max(hello.latest?.fetchedAt ?? 0, health.latest?.fetchedAt ?? 0) || null;
  });

  readonly anyStale = computed(() => {
    const v = this.view();
    return v.helloFreshness === 'stale' || v.healthFreshness === 'stale' || v.registration.stale;
  });

  readonly loading = computed(() => this.view().hello.loading || this.view().health.loading);
}
