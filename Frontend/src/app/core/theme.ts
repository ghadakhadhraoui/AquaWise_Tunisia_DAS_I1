import { computed, effect, Injectable, signal } from '@angular/core';

export type Theme = 'light' | 'dark';
export type ThemeChoice = Theme | 'system';
/** Also read by the small script in index.html, which sets the theme before the first paint. */
export const THEME_KEY = 'aquawise-theme';

/** Light or dark for the whole application. Without a saved choice it follows the operating system. */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly system = matchMedia('(prefers-color-scheme: dark)');
  private readonly systemTheme = signal<Theme>(this.system.matches ? 'dark' : 'light');
  readonly choice = signal<ThemeChoice>(readChoice());
  readonly theme = computed<Theme>(() => {
    const choice = this.choice();
    return choice === 'system' ? this.systemTheme() : choice;
  });

  constructor() {
    this.system.addEventListener('change', (event) =>
      this.systemTheme.set(event.matches ? 'dark' : 'light'),
    );
    // Another tab of AquaWise changed the theme.
    addEventListener('storage', (event) => {
      if (event.key === THEME_KEY) this.choice.set(readChoice());
    });
    effect(() => this.apply(this.theme()));
  }

  toggle(): void {
    this.choose(this.theme() === 'dark' ? 'light' : 'dark');
  }

  choose(choice: ThemeChoice): void {
    this.choice.set(choice);
    try {
      if (choice === 'system') localStorage.removeItem(THEME_KEY);
      else localStorage.setItem(THEME_KEY, choice);
    } catch {
      // Storage is blocked: the theme still changes, for this visit only.
    }
  }

  private apply(theme: Theme): void {
    const root = document.documentElement;
    if (root.dataset['theme'] !== theme) {
      root.classList.add('theme-changing');
      setTimeout(() => root.classList.remove('theme-changing'), 200);
    }
    root.dataset['theme'] = theme;
    document
      .querySelector('meta[name=theme-color]')
      ?.setAttribute('content', theme === 'dark' ? '#0d151b' : '#f6f8f9');
  }
}

function readChoice(): ThemeChoice {
  try {
    const saved = localStorage.getItem(THEME_KEY);
    return saved === 'light' || saved === 'dark' ? saved : 'system';
  } catch {
    return 'system';
  }
}
