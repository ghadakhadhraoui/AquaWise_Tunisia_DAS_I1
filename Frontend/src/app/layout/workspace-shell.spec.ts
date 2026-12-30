import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';
import { MENU } from './menu';
import { SIDEBAR_KEY, WorkspaceShell } from './workspace-shell';

@Component({ template: 'page' })
class Page {}

describe('WorkspaceShell', () => {
  const paths = MENU.flatMap((group) => group.items.map((item) => item.path));

  beforeEach(() => {
    localStorage.clear();
    vi.stubGlobal('matchMedia', () => ({ matches: false, addEventListener: () => {} }));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          {
            path: '',
            component: WorkspaceShell,
            children: paths.map((path) => ({ path: path.slice(1), component: Page })),
          },
        ]),
      ],
    });
  });
  afterEach(() => vi.unstubAllGlobals());

  async function open(path: string) {
    const harness = await RouterTestingHarness.create(path);
    harness.detectChanges();
    return { harness, page: harness.fixture.nativeElement as HTMLElement };
  }

  it('has a real route for every item of the menu', () => {
    const children = routes
      .find((route) => route.children)!
      .children!.map((route) => '/' + route.path);
    expect(paths).toHaveLength(13);
    for (const path of paths) expect(children).toContain(path);
  });

  it('marks one item as the current page and names it in the header', async () => {
    const { page } = await open('/water-budget');
    const current = page.querySelectorAll('nav [aria-current=page]');
    expect(current).toHaveLength(1);
    expect(current[0].textContent).toContain('Water Budget');
    expect(page.querySelector('.crumb')?.textContent).toContain('Irrigation');
  });

  it('collapses the sidebar and remembers it', async () => {
    const { harness, page } = await open('/overview');
    page.querySelector<HTMLButtonElement>('[aria-label="Collapse sidebar"]')!.click();
    harness.detectChanges();
    expect(page.querySelector('.shell')!.classList.contains('collapsed')).toBe(true);
    expect(localStorage.getItem(SIDEBAR_KEY)).toBe('collapsed');
    expect(page.querySelector('nav a')!.getAttribute('title')).toBe('Overview');
  });

  it('switches the theme from the header', async () => {
    const { harness, page } = await open('/overview');
    page.querySelector<HTMLButtonElement>('[aria-label="Switch to dark mode"]')!.click();
    harness.detectChanges();
    await harness.fixture.whenStable();
    expect(document.documentElement.dataset['theme']).toBe('dark');
    expect(page.querySelector('[aria-label="Switch to light mode"]')).not.toBeNull();
  });
});
