import { Component, inject } from '@angular/core';
import { MotionService } from '../core/motion';

/**
 * Topographic lines behind the page. Two layers of the same drawing move slowly in different directions.
 * Only "transform" is animated, so the browser moves two finished images and does not paint again.
 */
@Component({
  selector: 'aw-backdrop',
  template: '<i class="near"></i><i class="far"></i>',
  styleUrl: './backdrop.css',
  host: { 'aria-hidden': 'true' },
})
export class Backdrop {
  constructor() {
    inject(MotionService); // Applies the saved choice.
  }
}
