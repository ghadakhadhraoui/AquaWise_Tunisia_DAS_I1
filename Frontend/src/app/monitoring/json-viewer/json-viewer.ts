import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  input,
  signal,
} from '@angular/core';
import { formatClock } from '../format';
import type { EndpointState } from '../monitoring.models';
import { prettyJson, tokenizeJson } from './json-highlight';

/**
 * Shows the real response body of one endpoint, pretty-printed and syntax-highlighted.
 * If the latest attempt failed, the last successful body is shown and labelled STALE.
 */
@Component({
  selector: 'app-json-viewer',
  templateUrl: './json-viewer.html',
  styleUrl: './json-viewer.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class JsonViewer {
  readonly title = input.required<string>();
  /** Path on the backend service, e.g. /actuator/health. */
  readonly backendPath = input.required<string>();
  readonly state = input.required<EndpointState<unknown>>();

  readonly copyState = signal<'idle' | 'copied' | 'failed'>('idle');
  readonly formatClock = formatClock;

  private copyTimer: ReturnType<typeof setTimeout> | null = null;

  /** The response to display: the latest if it succeeded, else the last success (stale). */
  readonly shown = computed(() => {
    const { latest, lastSuccess } = this.state();
    if (latest?.ok) return latest;
    if (lastSuccess) return lastSuccess;
    return latest && latest.rawBody.trim() !== '' ? latest : null;
  });

  readonly stale = computed(() => {
    const { latest, lastSuccess } = this.state();
    return !!latest && !latest.ok && !!lastSuccess;
  });

  readonly failedLatest = computed(() => {
    const latest = this.state().latest;
    return latest && !latest.ok ? latest : null;
  });

  readonly pretty = computed(() => {
    const shown = this.shown();
    return shown ? prettyJson(shown.rawBody) : null;
  });

  readonly tokens = computed(() => {
    const pretty = this.pretty();
    if (!pretty) return [];
    return pretty.isJson
      ? tokenizeJson(pretty.text)
      : [{ text: pretty.text, kind: 'plain' as const }];
  });

  constructor() {
    inject(DestroyRef).onDestroy(() => {
      if (this.copyTimer) clearTimeout(this.copyTimer);
    });
  }

  async copy(): Promise<void> {
    const text = this.pretty()?.text;
    if (!text) return;
    try {
      await navigator.clipboard.writeText(text);
      this.copyState.set('copied');
    } catch {
      this.copyState.set('failed');
    }
    if (this.copyTimer) clearTimeout(this.copyTimer);
    this.copyTimer = setTimeout(() => this.copyState.set('idle'), 2000);
  }
}
