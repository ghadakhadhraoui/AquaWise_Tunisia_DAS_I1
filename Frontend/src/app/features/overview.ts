import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DemoActions } from '../core/demo-actions';
import { addDay, displayDate, periodDays, format, SAMPLE_DAY, totalGross, volume } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { Icon } from '../shared/icon';
import { Card, DemandChart, Heading, WorkspaceEmpty } from '../shared/presentation';

@Component({
  imports: [RouterLink, Icon, Card, DemandChart, Heading, WorkspaceEmpty],
  templateUrl: './overview.html',
})
export class Overview {
  readonly store = inject(DemoStore);
  readonly actions = inject(DemoActions);
  readonly today = displayDate(SAMPLE_DAY, { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
  readonly range = displayDate(SAMPLE_DAY) + ' – ' + displayDate(addDay(SAMPLE_DAY, 6));
  readonly days = computed(() => periodDays(this.store.plot(), SAMPLE_DAY, 7));
  readonly gross = computed(() => this.days()[0]?.gross ?? null);
  readonly total = computed(() => totalGross(this.days()));
  readonly planted = computed(() => this.store.plots().filter(plot => plot.crop).length);
  readonly volume = volume;
  readonly format = format;
  readonly date = displayDate;
  readonly abs = Math.abs;
}
