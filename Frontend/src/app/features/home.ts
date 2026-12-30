import { Component, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { account } from '../core/login';
import { ThemeService } from '../core/theme';
import { MENU } from '../layout/menu';
import { Backdrop } from '../layout/backdrop';
import { Icon } from '../shared/icon';

/** Public first page. It explains the application and leads to the workspace. */
@Component({
  imports: [RouterLink, Icon, Backdrop],
  templateUrl: './home.html',
  styleUrl: './home.css',
})
export class HomePage {
  readonly themes = inject(ThemeService);
  readonly account = account;
  readonly groups = MENU.filter((group) => group.label === 'Irrigation' || group.label === 'Farm');
  readonly about: Record<string, string> = {
    '/live': 'Plan a day, record it and see the difference.',
    '/season-supply': 'Weekly plans, water supply and the whole season of a crop.',
    '/water-planner': 'The water of one day, from the forecast.',
    '/water-budget': 'Until when your basin covers what you planned.',
    '/irrigation-journal': 'What you really applied, day by day.',
    '/my-farm': 'Farms, plots and how each one is irrigated.',
    '/weather-soil': 'Conditions now, the next seven days and the soil.',
    '/ms2-environment': 'Your own limits for heat, rain and dry spells.',
    '/crop-advisor': 'Whether a crop suits your plot and your date.',
    '/leaf-check': 'The visible colours of a leaf, from a photo.',
  };

  constructor() {
    // An older address of the environment workspace.
    if (location.hash === '#ms2-environment') void inject(Router).navigateByUrl('/ms2-environment');
  }
}
