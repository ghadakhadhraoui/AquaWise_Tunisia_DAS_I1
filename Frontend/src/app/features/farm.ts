import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DemoActions } from '../core/demo-actions';
import { displayDate } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { Icon } from '../shared/icon';
import { Heading, WorkspaceEmpty } from '../shared/presentation';

@Component({ imports: [RouterLink, Icon, Heading, WorkspaceEmpty], templateUrl: './farm.html' })
export class FarmPage {
  readonly store = inject(DemoStore);
  readonly actions = inject(DemoActions);
  readonly total = computed(() => this.store.plots().reduce((amount, plot) => amount + plot.area, 0));
  readonly date = displayDate;
}
