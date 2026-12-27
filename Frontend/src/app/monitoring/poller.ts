/**
 * Runs an async task repeatedly without ever overlapping two runs.
 *
 * It uses a chain of setTimeout calls instead of setInterval: the next run is scheduled only after
 * the current one has finished, so a slow backend can never cause requests to pile up.
 */
export class Poller {
  private timer: ReturnType<typeof setTimeout> | null = null;
  private inFlight: Promise<void> | null = null;
  private controller = new AbortController();
  private stopped = false;
  private readonly task: (signal: AbortSignal) => Promise<void>;
  private readonly intervalMs: () => number;
  private readonly autoRefresh: () => boolean;

  constructor(
    task: (signal: AbortSignal) => Promise<void>,
    intervalMs: () => number,
    autoRefresh: () => boolean,
  ) {
    this.task = task;
    this.intervalMs = intervalMs;
    this.autoRefresh = autoRefresh;
  }

  get busy(): boolean {
    return this.inFlight !== null;
  }

  /** Runs now. If a run is already in progress, returns that run instead of starting a second one. */
  run(): Promise<void> {
    if (this.stopped) return Promise.resolve();
    if (this.inFlight) return this.inFlight;
    this.clearTimer();
    this.inFlight = this.task(this.controller.signal)
      .catch((error: unknown) => console.error('Monitoring poll failed', error))
      .finally(() => {
        this.inFlight = null;
        this.schedule();
      });
    return this.inFlight;
  }

  /** Call after the interval or auto-refresh setting changes. */
  reschedule(): void {
    if (this.inFlight) return; // the running task schedules the next run when it ends
    this.clearTimer();
    this.schedule();
  }

  /** Stops timers and cancels in-flight requests. Called when the owning component is destroyed. */
  stop(): void {
    this.stopped = true;
    this.clearTimer();
    this.controller.abort();
  }

  private schedule(): void {
    if (this.stopped || !this.autoRefresh()) return;
    this.timer = setTimeout(() => void this.run(), this.intervalMs());
  }

  private clearTimer(): void {
    if (this.timer !== null) {
      clearTimeout(this.timer);
      this.timer = null;
    }
  }
}
