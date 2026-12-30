import { TestBed } from '@angular/core/testing';
import { THEME_KEY, ThemeService } from './theme';

/** jsdom has no matchMedia: this one plays the operating system. */
function system(dark: boolean) {
  const listeners: ((event: { matches: boolean }) => void)[] = [];
  vi.stubGlobal('matchMedia', () => ({
    matches: dark,
    addEventListener: (_: string, listener: (event: { matches: boolean }) => void) =>
      listeners.push(listener),
  }));
  return { change: (matches: boolean) => listeners.forEach((listener) => listener({ matches })) };
}

describe('ThemeService', () => {
  const shown = () => document.documentElement.dataset['theme'];
  function start() {
    const themes = TestBed.inject(ThemeService);
    TestBed.tick();
    return themes;
  }

  beforeEach(() => {
    localStorage.clear();
    delete document.documentElement.dataset['theme'];
  });
  afterEach(() => vi.unstubAllGlobals());

  it('follows the operating system until the farmer chooses', () => {
    const os = system(true);
    const themes = start();
    expect(shown()).toBe('dark');
    expect(localStorage.getItem(THEME_KEY)).toBeNull();
    os.change(false);
    TestBed.tick();
    expect(shown()).toBe('light');

    themes.toggle();
    TestBed.tick();
    expect(shown()).toBe('dark');
    os.change(false); // The device no longer decides.
    TestBed.tick();
    expect(shown()).toBe('dark');
  });

  it('keeps the choice for the next visit', () => {
    system(false);
    start().toggle();
    expect(localStorage.getItem(THEME_KEY)).toBe('dark');
    TestBed.resetTestingModule();
    start();
    expect(shown()).toBe('dark');
  });

  it('can go back to the theme of the device', () => {
    system(false);
    localStorage.setItem(THEME_KEY, 'dark');
    const themes = start();
    themes.choose('system');
    TestBed.tick();
    expect(shown()).toBe('light');
    expect(localStorage.getItem(THEME_KEY)).toBeNull();
  });

  it('ignores a damaged value in the storage', () => {
    system(false);
    localStorage.setItem(THEME_KEY, 'purple');
    start();
    expect(shown()).toBe('light');
  });
});
