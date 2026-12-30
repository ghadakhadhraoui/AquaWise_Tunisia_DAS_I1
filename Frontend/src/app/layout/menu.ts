import { IconName } from '../shared/icon';

export interface Destination {
  path: string;
  label: string;
  icon: IconName;
}
export interface MenuGroup {
  label: string;
  items: Destination[];
}

/** The menu of the application, in the order of the farmer's work. */
export const MENU: MenuGroup[] = [
  {
    label: '',
    items: [{ path: '/overview', label: 'Overview', icon: 'overview' }],
  },
  {
    label: 'Irrigation',
    items: [
      { path: '/live', label: 'Live Irrigation', icon: 'water' },
      { path: '/season-supply', label: 'Season & Supply', icon: 'season' },
      { path: '/water-planner', label: 'Water Planner', icon: 'planner' },
      { path: '/water-budget', label: 'Water Budget', icon: 'budget' },
      { path: '/irrigation-journal', label: 'Irrigation Journal', icon: 'journal' },
    ],
  },
  {
    label: 'Farm',
    items: [
      { path: '/my-farm', label: 'My Farm', icon: 'farm' },
      { path: '/weather-soil', label: 'Weather & Soil', icon: 'weather' },
      { path: '/ms2-environment', label: 'Weather Alerts', icon: 'alerts' },
      { path: '/crop-advisor', label: 'Crop Advisor', icon: 'crop' },
      { path: '/leaf-check', label: 'Leaf Check', icon: 'leaf' },
    ],
  },
  {
    label: 'System',
    items: [
      { path: '/technical/system-monitor', label: 'System Monitor', icon: 'monitor' },
      { path: '/settings', label: 'Settings', icon: 'settings' },
    ],
  },
];
