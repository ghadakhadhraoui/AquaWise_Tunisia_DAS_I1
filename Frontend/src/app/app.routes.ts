import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'live' },
  { path: 'live', title: 'Live irrigation · AquaWise Tunisia', loadComponent: () => import('./features/live').then(m => m.LivePage) },
  { path: 'season-supply', title: 'Season & Supply · AquaWise Tunisia', loadComponent: () => import('./features/season').then(m => m.SeasonPage) },
  { path: 'overview', title: 'Overview · AquaWise Tunisia', loadComponent: () => import('./features/overview').then(m => m.Overview) },
  { path: 'my-farm', title: 'My Farm · AquaWise Tunisia', loadComponent: () => import('./features/farm').then(m => m.FarmPage) },
  { path: 'weather-soil', title: 'Weather & Soil · AquaWise Tunisia', loadComponent: () => import('./features/environment').then(m => m.Environment) },
  { path: 'crop-advisor', title: 'Crop Advisor · AquaWise Tunisia', loadComponent: () => import('./features/crops').then(m => m.CropsPage) },
  { path: 'water-planner', title: 'Water Planner · AquaWise Tunisia', loadComponent: () => import('./features/planner').then(m => m.Planner) },
  { path: 'water-budget', title: 'Water Budget · AquaWise Tunisia', loadComponent: () => import('./features/budget').then(m => m.BudgetPage) },
  { path: 'irrigation-journal', title: 'Irrigation Journal · AquaWise Tunisia', loadComponent: () => import('./features/journal').then(m => m.JournalPage) },
  { path: 'leaf-check', title: 'Leaf Check · AquaWise Tunisia', loadComponent: () => import('./features/leaf').then(m => m.LeafPage) },
  { path: 'notifications', title: 'Notifications · AquaWise Tunisia', loadComponent: () => import('./features/account').then(m => m.Notifications) },
  { path: 'settings', title: 'Settings · AquaWise Tunisia', loadComponent: () => import('./features/account').then(m => m.Settings) },
  { path: 'welcome', title: 'Welcome · AquaWise Tunisia', loadComponent: () => import('./features/account').then(m => m.Welcome) },
  { path: 'technical/system-monitor', title: 'System Monitor · AquaWise Tunisia', loadComponent: () => import('./features/system-monitor').then(m => m.SystemMonitor) },
  { path: '**', redirectTo: 'live' },
  { path: 'live', title: 'Live irrigation · AquaWise Tunisia', loadComponent: () => import('./features/live').then(m => m.LivePage) },
];
