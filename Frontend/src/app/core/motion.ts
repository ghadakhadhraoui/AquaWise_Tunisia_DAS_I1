import { effect, Injectable, signal } from '@angular/core';

export const MOTION_KEY = 'aquawise-motion';

/** Whether the background lines move. The farmer can stop them; the device can also ask for less motion (CSS). */
@Injectable({ providedIn: 'root' })
export class MotionService {
  readonly moving = signal(read());

  constructor() {
    effect(() => (document.documentElement.dataset['motion'] = this.moving() ? 'on' : 'off'));
  }

  choose(moving: boolean): void {
    this.moving.set(moving);
    try {
      if (moving) localStorage.removeItem(MOTION_KEY);
      else localStorage.setItem(MOTION_KEY, 'off');
    } catch {
      // Storage is blocked: the choice lasts for this visit.
    }
  }
}

function read(): boolean {
  try {
    return localStorage.getItem(MOTION_KEY) !== 'off';
  } catch {
    return true;
  }
}
