import { Component, computed, ElementRef, inject, signal, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { account, signIn } from '../core/login';
import { ThemeService } from '../core/theme';
import { Icon } from '../shared/icon';
import { Backdrop } from './backdrop';
import { MENU } from './menu';

export const SIDEBAR_KEY = 'aquawise-sidebar';

/** Sidebar and header around every page of the workspace. */
@Component({
  selector: 'aw-workspace-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Icon, Backdrop],
  templateUrl: './workspace-shell.html',
  styleUrl: './workspace-shell.css',
})
export class WorkspaceShell {
  private readonly router = inject(Router);
  readonly themes = inject(ThemeService);
  readonly account = account;
  readonly groups = MENU;
  /** The drawer of a small screen. */
  readonly menu = signal(false);
  /** Icons only, on a large screen. Remembered between visits. */
  readonly collapsed = signal(localStorage.getItem(SIDEBAR_KEY) === 'collapsed');

  private readonly url = toSignal(
    this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      map((event) => event.urlAfterRedirects.split(/[?#]/)[0]),
    ),
    { initialValue: this.router.url.split(/[?#]/)[0] },
  );
  readonly group = computed(() =>
    MENU.find((group) => group.items.some((item) => item.path === this.url())),
  );
  readonly page = computed(
    () => this.group()?.items.find((item) => item.path === this.url())?.label ?? '',
  );

  readonly trigger = viewChild<ElementRef<HTMLButtonElement>>('openMenu');
  readonly closeButton = viewChild<ElementRef<HTMLButtonElement>>('closeMenu');
  readonly content = viewChild.required<ElementRef<HTMLElement>>('main');

  login(): void {
    void signIn(this.router.url);
  }

  collapse(): void {
    this.collapsed.update((value) => !value);
    localStorage.setItem(SIDEBAR_KEY, this.collapsed() ? 'collapsed' : 'open');
  }

  open(): void {
    this.menu.set(true);
    requestAnimationFrame(() => this.closeButton()?.nativeElement.focus());
  }

  close(returnFocus = true): void {
    const wasOpen = this.menu();
    this.menu.set(false);
    if (wasOpen && returnFocus) this.trigger()?.nativeElement.focus();
    if (wasOpen && !returnFocus) requestAnimationFrame(() => this.content().nativeElement.focus());
  }

  skip(event: Event): void {
    event.preventDefault();
    this.content().nativeElement.focus();
  }

  drawerKeys(event: KeyboardEvent, drawer: HTMLElement): void {
    if (!this.menu()) return;
    if (event.key === 'Escape') {
      event.preventDefault();
      this.close();
    }
    if (event.key !== 'Tab') return;
    const focusable = Array.from(drawer.querySelectorAll<HTMLElement>('a, button')).filter(
      (item) => item.offsetParent,
    );
    const first = focusable[0];
    const last = focusable[focusable.length - 1];
    if (event.shiftKey && document.activeElement === first) {
      event.preventDefault();
      last?.focus();
    }
    if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault();
      first?.focus();
    }
  }
}
