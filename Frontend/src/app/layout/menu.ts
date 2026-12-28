import { IconName } from '../shared/icon';

export interface Destination { path: string; label: string; icon: IconName }

/** The menu of every page. The weather workspace shows the same list, so the way back is always in the same place. */
export const MENU: Destination[] = [
  { path: '/live', label: 'Live irrigation', icon: 'water' },
  { path: '/season-supply', label: 'Season & Supply', icon: 'crop' },
  { path: '/overview', label: 'Overview', icon: 'overview' },
  { path: '/my-farm', label: 'My Farm', icon: 'farm' },
  { path: '/weather-soil', label: 'Weather & Soil', icon: 'weather' },
  { path: '/crop-advisor', label: 'Crop Advisor', icon: 'crop' },
  { path: '/water-planner', label: 'Water Planner', icon: 'water' },
  { path: '/water-budget', label: 'Water Budget', icon: 'budget' },
  { path: '/irrigation-journal', label: 'Irrigation Journal', icon: 'journal' },
  { path: '/leaf-check', label: 'Leaf Check', icon: 'leaf' },
];
/** Its own workspace: opened with a normal link, not by the router. */
export const WEATHER_ALERTS: Destination = { path: '/ms2-environment#rules', label: 'Weather alerts', icon: 'bell' };
