import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { addDay, displayDate, SAMPLE_DAY, WEEK_ET0, WEEK_RAIN } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { Icon } from '../shared/icon';
import { Card, Heading, WorkspaceEmpty } from '../shared/presentation';

@Component({ imports: [RouterLink, Icon, Card, Heading, WorkspaceEmpty], templateUrl: './environment.html' })
export class Environment {
  readonly store = inject(DemoStore);
  readonly weather = WEEK_ET0.map((et, i) => ({ day: displayDate(addDay(SAMPLE_DAY, i)),
    weekday: new Date(addDay(SAMPLE_DAY, i) + 'T00:00:00Z').toLocaleDateString('en', { weekday: 'short', timeZone: 'UTC' }), et, rain: WEEK_RAIN[i] }));
  readonly maxEt0 = Math.max(...WEEK_ET0);
}
