import { Component } from '@angular/core';
import { Dashboard } from '../monitoring/dashboard/dashboard';
import { PREVIEW_PATH } from '../core/water-api';

@Component({
  imports: [Dashboard],
  template: `
    <section class="monitor-boundary" aria-label="Technical system monitor">
      <nav class="monitor-access" aria-label="Local technical tools">
        <a href="http://localhost:8761/" target="_blank" rel="noopener">Eureka</a>
        <a href="http://localhost:8084/swagger-ui.html" target="_blank" rel="noopener">MS4 Swagger</a>
        <a [href]="preview" target="_blank" rel="noopener">Gateway preview</a>
      </nav>
      <app-dashboard />
    </section>
  `,
})
export class SystemMonitor {
  readonly preview = 'http://localhost:8080' + PREVIEW_PATH + '?et0=6&kc=1.15&areaM2=5000&efficiency=0.9';
}
