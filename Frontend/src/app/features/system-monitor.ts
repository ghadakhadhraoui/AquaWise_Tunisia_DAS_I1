import { Component } from '@angular/core';
import { Dashboard } from '../monitoring/dashboard/dashboard';
import { Heading } from '../shared/presentation';

@Component({
  imports: [Dashboard, Heading],
  template: `
    <aw-heading
      title="System Monitor"
      description="Technical state of the services behind AquaWise, measured from this browser."
    >
      <a class="btn" href="http://localhost:8761/" target="_blank" rel="noopener">Eureka</a>
      <a
        class="btn"
        href="http://localhost:18080/ms4/swagger-ui/index.html"
        target="_blank"
        rel="noopener"
        >MS4 Swagger</a
      >
      <a
        class="btn"
        href="http://localhost:18080/ms6/swagger-ui/index.html"
        target="_blank"
        rel="noopener"
        >MS6 Swagger</a
      >
    </aw-heading>
    <app-dashboard />
  `,
  styles: ':host { display: grid; grid-template-columns: minmax(0, 1fr); gap: 16px }',
})
export class SystemMonitor {}
