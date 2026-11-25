import { Component } from '@angular/core';
import { Dashboard } from './monitoring/dashboard/dashboard';

/**
 * Application shell. The six /hello checks that used to live here now run in
 * monitoring/system-monitor.store.ts with the same URLs, content-type rule and 3 s timeout.
 */
@Component({
  selector: 'app-root',
  imports: [Dashboard],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {}
