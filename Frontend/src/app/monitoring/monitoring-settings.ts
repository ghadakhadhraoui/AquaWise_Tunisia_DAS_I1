import { Injectable, signal } from '@angular/core';
import { DEFAULT_POLLING_INTERVAL, POLLING_INTERVAL_OPTIONS } from './services.config';

/** Polling preferences shared by the whole dashboard and by the MS4 inspector. */
@Injectable({ providedIn: 'root' })
export class MonitoringSettings {
  readonly intervalOptions = POLLING_INTERVAL_OPTIONS;
  readonly intervalMs = signal(DEFAULT_POLLING_INTERVAL);
  readonly autoRefresh = signal(true);

  private readonly refreshListeners = new Set<() => void>();

  /** Registers a callback for the "Refresh now" button. Returns the unsubscribe function. */
  onRefreshRequested(listener: () => void): () => void {
    this.refreshListeners.add(listener);
    return () => this.refreshListeners.delete(listener);
  }

  requestRefresh(): void {
    this.refreshListeners.forEach((listener) => listener());
  }
}
