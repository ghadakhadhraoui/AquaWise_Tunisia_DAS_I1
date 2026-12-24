import { Component } from '@angular/core';
import { Dashboard } from '../monitoring/dashboard/dashboard';


@Component({
  imports: [Dashboard],
  template: `
    <section class="monitor-boundary" aria-label="Technical system monitor">
      <nav class="monitor-access" aria-label="Local technical tools">
        <a href="http://localhost:8761/" target="_blank" rel="noopener">Eureka</a>
        <a href="http://localhost:18080/ms4/swagger-ui/index.html" target="_blank" rel="noopener">MS4 Swagger</a>
        <a href="http://localhost:18080/ms6/swagger-ui/index.html" target="_blank" rel="noopener">MS6 Swagger</a>
      </nav>
      <app-dashboard />
    </section>
  `,
})
export class SystemMonitor {
}
