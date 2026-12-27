import { account } from '../core/login';
import { Component, ElementRef, computed, inject, signal, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { DemoActions } from '../core/demo-actions';
import { DemoStore } from '../core/demo-store';
import { DemoDialog } from '../shared/demo-dialog';
import { Icon, IconName } from '../shared/icon';

interface Destination { path: string; label: string; icon: IconName }
const FARMER: Destination[] = [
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

@Component({
  selector: 'aw-workspace-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, DemoDialog, Icon],
  templateUrl: './workspace-shell.html',
})
export class WorkspaceShell {
  private readonly router = inject(Router);
  readonly account = account;
  readonly store = inject(DemoStore);
  readonly actions = inject(DemoActions);
  readonly menu = signal(false);
  readonly farmer = FARMER;
  readonly other: Destination[] = [
    { path: '/settings', label: 'Settings', icon: 'settings' },
    { path: '/notifications', label: 'Notifications', icon: 'bell' },
    { path: '/welcome', label: 'Welcome', icon: 'overview' },
    { path: '/technical/system-monitor', label: 'System Monitor', icon: 'monitor' },
  ];
  private readonly url = toSignal(this.router.events.pipe(
    filter((event): event is NavigationEnd => event instanceof NavigationEnd),
    map(event => event.urlAfterRedirects.split(/[?#]/)[0]),
  ), { initialValue: this.router.url });
  readonly page = computed(() => [...this.farmer, ...this.other].find(route => route.path === this.url())?.label ?? 'Overview');
  readonly live = computed(() => ['/live', '/season-supply', '/leaf-check'].includes(this.url()));
  readonly technical = computed(() => this.page() === 'System Monitor');
  readonly trigger = viewChild<ElementRef<HTMLButtonElement>>('openMenu');
  readonly closeButton = viewChild<ElementRef<HTMLButtonElement>>('closeMenu');
  readonly content = viewChild.required<ElementRef<HTMLElement>>('main');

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
    if (event.key === 'Escape') { event.preventDefault(); this.close(); }
    if (event.key !== 'Tab') return;
    const focusable = Array.from(drawer.querySelectorAll<HTMLElement>('a, button'));
    const first = focusable[0];
    const last = focusable[focusable.length - 1];
    if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last?.focus(); }
    if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first?.focus(); }
  }
}
