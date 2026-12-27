import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { DemoActions } from '../core/demo-actions';
import { displayDate, format, volume } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { Icon } from '../shared/icon';
import { Card, Heading, WorkspaceEmpty } from '../shared/presentation';

@Component({ imports: [ReactiveFormsModule, Icon, Card, Heading, WorkspaceEmpty], templateUrl: './journal.html' })
export class JournalPage {
  readonly store = inject(DemoStore);
  readonly actions = inject(DemoActions);
  readonly filter = new FormControl('', { nonNullable: true });
  private readonly dateFilter = toSignal(this.filter.valueChanges, { initialValue: '' });
  readonly logs = computed(() => this.store.logs().filter(item => !this.dateFilter() || item.day === this.dateFilter()));
  readonly comparison = computed(() => {
    const logs = this.logs();
    return [...new Set(logs.map(item => item.day))].slice(0, 7).reverse().map(day => {
      const items = logs.filter(item => item.day === day);
      const estimates = [...new Set(items.map(item => item.estimateAtEntry ?? null))];
      return { day, estimate: estimates.length === 1 ? estimates[0] : null,
        volume: items.reduce((sum, item) => sum + item.volume, 0) };
    });
  });
  readonly max = computed(() => Math.max(1, ...this.comparison().flatMap(row => [row.estimate ?? 0, row.volume])));
  readonly format = format;
  readonly volume = volume;
  readonly date = displayDate;
}
