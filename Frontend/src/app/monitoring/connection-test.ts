import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom, timeout } from 'rxjs';

interface Connection {
  target: string;
  targetUrl: string;
  response: string;
}

/** Asks MS2 to find MS4 in Eureka and to call it. The browser does not call MS4 itself. */
@Component({
  selector: 'app-connection-test',
  template: `
    <div class="card box">
      <div>
        <h3>MS2 → Eureka → MS4</h3>
        <p aria-live="polite">
          @switch (state()) {
            @case ('CONNECTED') {
              MS4 answered “{{ connection()?.response }}”. Found in Eureka as
              {{ connection()?.target }}, called at
              <span class="mono">{{ connection()?.targetUrl }}</span
              >.
            }
            @case ('UNAVAILABLE') {
              MS2 could not reach MS4. Check that MS4 is running, wait about 30 seconds, then test
              again.
            }
            @case ('CHECKING') {
              MS2 is looking for MS4 in Eureka…
            }
            @default {
              MS2 finds MS4 in Eureka, then calls it over HTTP.
            }
          }
        </p>
      </div>
      @if (state() === 'CONNECTED') {
        <span class="badge badge--ok">Connected</span>
      }
      @if (state() === 'UNAVAILABLE') {
        <span class="badge badge--bad">Unavailable</span>
      }
      <button type="button" class="btn" [disabled]="state() === 'CHECKING'" (click)="check()">
        Test connection
      </button>
    </div>
  `,
  styles: `
    .box {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 12px;
      padding: 14px 16px;
    }
    .box > div {
      flex: 1 1 300px;
      min-width: 0;
    }
    p {
      overflow-wrap: anywhere;
    }
  `,
})
export class ConnectionTest {
  private readonly http = inject(HttpClient);
  readonly state = signal<'IDLE' | 'CHECKING' | 'CONNECTED' | 'UNAVAILABLE'>('IDLE');
  readonly connection = signal<Connection | null>(null);

  async check(): Promise<void> {
    this.state.set('CHECKING');
    try {
      const url = '/api/ms2/api/v1/environment/connections/MS4';
      this.connection.set(
        await firstValueFrom(this.http.get<Connection>(url).pipe(timeout(10000))),
      );
      this.state.set('CONNECTED');
    } catch {
      this.state.set('UNAVAILABLE');
    }
  }
}
