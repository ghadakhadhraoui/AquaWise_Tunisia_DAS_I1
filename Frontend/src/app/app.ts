import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ThemeService } from './core/theme';
import { ConfirmDialog } from './shared/confirm';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, ConfirmDialog],
  template: '<router-outlet /><aw-confirm />',
})
export class App {
  constructor() {
    inject(ThemeService); // Follows the saved choice and the operating system from the first page.
  }
}
