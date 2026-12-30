import { inject } from '@angular/core';
import { Router, Routes } from '@angular/router';
import { WorkspaceShell } from './layout/workspace-shell';

const title = (page: string) => `${page} · AquaWise Tunisia`;

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'AquaWise Tunisia',
    loadComponent: () => import('./features/home').then((m) => m.HomePage),
  },
  { path: 'ms2-home', redirectTo: '' },
  {
    path: '',
    component: WorkspaceShell,
    children: [
      {
        path: 'overview',
        title: title('Overview'),
        loadComponent: () => import('./features/overview').then((m) => m.Overview),
      },
      {
        path: 'live',
        title: title('Live Irrigation'),
        loadComponent: () => import('./features/live').then((m) => m.LivePage),
      },
      {
        path: 'season-supply',
        title: title('Season & Supply'),
        loadComponent: () => import('./features/season').then((m) => m.SeasonPage),
      },
      {
        path: 'my-farm',
        title: title('My Farm'),
        loadComponent: () => import('./features/farm').then((m) => m.FarmPage),
      },
      {
        path: 'weather-soil',
        title: title('Weather & Soil'),
        loadComponent: () => import('./features/environment').then((m) => m.Environment),
      },
      {
        path: 'ms2-environment',
        title: title('Weather Alerts'),
        loadComponent: () =>
          import('./features/weather-alerts/weather-alerts').then((m) => m.WeatherAlerts),
      },
      {
        path: 'crop-advisor',
        title: title('Crop Advisor'),
        loadComponent: () => import('./features/crops').then((m) => m.CropsPage),
      },
      {
        path: 'water-planner',
        title: title('Water Planner'),
        loadComponent: () => import('./features/live').then((m) => m.LivePage),
      },
      {
        path: 'water-budget',
        title: title('Water Budget'),
        loadComponent: () => import('./features/season').then((m) => m.SeasonPage),
      },
      {
        path: 'irrigation-journal',
        title: title('Irrigation Journal'),
        loadComponent: () => import('./features/live').then((m) => m.LivePage),
      },
      {
        path: 'leaf-check',
        title: title('Leaf Check'),
        loadComponent: () => import('./features/leaf').then((m) => m.LeafPage),
      },
      {
        path: 'settings',
        title: title('Settings'),
        loadComponent: () => import('./features/settings').then((m) => m.Settings),
      },
      {
        path: 'technical/system-monitor',
        title: title('System Monitor'),
        loadComponent: () => import('./features/system-monitor').then((m) => m.SystemMonitor),
      },
      // Older addresses that are still valid
      {
        path: 'notifications',
        redirectTo: () => inject(Router).parseUrl('/ms2-environment#notifications'),
      },
      { path: 'welcome', redirectTo: 'overview' },
      { path: '**', redirectTo: 'live' },
    ],
  },
];
