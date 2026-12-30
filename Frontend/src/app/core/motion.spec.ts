import { TestBed } from '@angular/core/testing';
import { MOTION_KEY, MotionService } from './motion';

describe('MotionService', () => {
  const shown = () => document.documentElement.dataset['motion'];
  function start() {
    const motion = TestBed.inject(MotionService);
    TestBed.tick();
    return motion;
  }
  beforeEach(() => localStorage.clear());

  it('moves by default, stops when asked and remembers it', () => {
    const motion = start();
    expect(shown()).toBe('on');
    motion.choose(false);
    TestBed.tick();
    expect(shown()).toBe('off');
    expect(localStorage.getItem(MOTION_KEY)).toBe('off');

    TestBed.resetTestingModule();
    const next = start();
    expect(shown()).toBe('off');
    next.choose(true);
    TestBed.tick();
    expect(shown()).toBe('on');
    expect(localStorage.getItem(MOTION_KEY)).toBeNull();
  });
});
