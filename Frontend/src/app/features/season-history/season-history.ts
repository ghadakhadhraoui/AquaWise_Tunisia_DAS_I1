import { HttpErrorResponse } from '@angular/common/http';
import { DatePipe, DecimalPipe, TitleCasePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import {
  monthName,
  SavedSeason,
  SeasonApi,
  SeasonComparison,
  seasonMonths,
  seasonProblem,
  SeasonSummary,
} from '../../core/season-api';
import { signIn } from '../../core/login';
import { ConfirmService } from '../../shared/confirm';
import { Icon } from '../../shared/icon';
import { Card } from '../../shared/presentation';
import { SeasonComparisonView } from './season-comparison';
import { SeasonDetails } from './season-details';

/** The active planting of the plot, with the length of its season (MS3). */
export interface SeasonCrop {
  plantingId: string;
  cropName: string;
  firstDay: string;
  days: number;
}

/** Save, list, open, compare and delete the seasonal estimates of one plot. All the data comes from MS4. */
@Component({
  selector: 'aw-season-history',
  imports: [
    Card,
    Icon,
    DatePipe,
    DecimalPipe,
    TitleCasePipe,
    FormsModule,
    SeasonDetails,
    SeasonComparisonView,
  ],
  templateUrl: './season-history.html',
  styleUrl: './season-history.css',
})
export class SeasonHistory {
  readonly plotId = input.required<string>();
  /** null when no planting is active: the saved estimates stay readable, but a new one is not possible. */
  readonly crop = input<SeasonCrop | null>(null);
  readonly closedPlantings = input<readonly string[]>([]);
  /** True while the page still reads the plantings: "no active planting" is not known yet. */
  readonly waiting = input(false);

  private readonly api = inject(SeasonApi);
  private readonly confirm = inject(ConfirmService);
  private readonly router = inject(Router);
  readonly monthName = monthName;

  readonly rows = signal<SeasonSummary[]>([]);
  readonly state = signal<'loading' | 'ready' | 'failed'>('loading');
  /** The action in progress, or an empty text. */
  readonly busy = signal('');
  readonly error = signal('');
  readonly expired = signal(false);
  readonly message = signal('');
  readonly duplicate = signal(false);
  readonly details = signal<SavedSeason | null>(null);
  readonly compared = signal<{
    first: SeasonSummary;
    second: SeasonSummary;
    answer: SeasonComparison;
  } | null>(null);
  readonly selected = signal<readonly string[]>([]);

  readonly startMonths = computed(() => {
    const crop = this.crop();
    return crop ? seasonMonths(crop.firstDay, crop.days) : [];
  });
  readonly fromMonth = signal('');
  /** From 1 month to the end of the season. The API accepts at most 12. */
  readonly lengths = computed(() => {
    const left = this.startMonths().length - this.startMonths().indexOf(this.fromMonth());
    return Array.from({ length: Math.min(left, 12) }, (_, i) => i + 1);
  });
  readonly months = signal(1);
  label = '';

  constructor() {
    effect(() => {
      this.plotId();
      untracked(() => {
        this.closePanels();
        this.selected.set([]);
        this.label = '';
        void this.load();
      });
    });
    effect(() => {
      const months = this.startMonths();
      const today = new Date()
        .toLocaleDateString('sv-SE', { timeZone: 'Africa/Tunis' })
        .slice(0, 7);
      untracked(() => {
        this.fromMonth.set(months.includes(today) ? today : (months[0] ?? ''));
        this.months.set(Math.min(3, this.lengths().length));
      });
    });
  }

  chooseStart(month: string): void {
    this.fromMonth.set(month);
    this.months.set(Math.min(this.months(), this.lengths().length));
  }

  async load(): Promise<void> {
    const plot = this.plotId();
    this.state.set('loading');
    this.rows.set([]);
    try {
      const rows = await this.api.list(plot);
      if (plot !== this.plotId()) return; // Another plot was chosen while this one was loading.
      this.rows.set(rows);
      this.state.set('ready');
    } catch (error) {
      if (plot !== this.plotId()) return;
      this.fail(error);
      this.state.set('failed');
    }
  }

  save(): void {
    const crop = this.crop();
    if (!crop || !this.fromMonth()) return;
    void this.run('Calculating the season', async () => {
      const { estimate, alreadySaved } = await this.api.save({
        plantingId: crop.plantingId,
        fromMonth: this.fromMonth(),
        months: Number(this.months()),
        label: this.label.trim() || null,
      });
      if (estimate.plotId !== this.plotId()) return;
      this.duplicate.set(alreadySaved);
      this.message.set(
        alreadySaved
          ? `Already in your history as “${estimate.label ?? 'without a label'}”. Nothing new was saved, and its label did not change.`
          : 'Saved in your history. These are the saved values.',
      );
      if (!alreadySaved) this.label = '';
      this.compared.set(null);
      this.details.set(estimate);
      this.rows.set(await this.api.list(this.plotId()));
    });
  }

  open(row: SeasonSummary): void {
    void this.run('Opening', async () => {
      const estimate = await this.api.get(row.id);
      this.compared.set(null);
      this.details.set(estimate);
    });
  }

  toggle(id: string): void {
    this.selected.update((ids) =>
      ids.includes(id) ? ids.filter((item) => item !== id) : [...ids, id],
    );
  }

  /** The older estimate is A and the newer one is B, so a difference reads "newer minus older". */
  compare(): void {
    const [first, second] = this.rows()
      .filter((row) => this.selected().includes(row.id))
      .sort((a, b) => a.createdAt.localeCompare(b.createdAt));
    if (!first || !second) return;
    void this.run('Comparing', async () => {
      const answer = await this.api.compare(first.id, second.id);
      this.details.set(null);
      this.compared.set({ first, second, answer });
    });
  }

  login(): void {
    void signIn(this.router.url);
  }

  async remove(row: SeasonSummary): Promise<void> {
    const name = row.label ?? `${monthName(row.fromMonth)}, without a label`;
    const question = {
      title: 'Delete this estimate?',
      text: `“${name}” will disappear from your saved estimates.`,
      action: 'Delete estimate',
      danger: true,
    };
    if (!(await this.confirm.ask(question))) return;
    void this.run('Deleting', async () => {
      await this.api.remove(row.id);
      this.forget(row.id);
      this.message.set(`“${name}” was deleted from your history.`);
    });
  }

  closePanels(): void {
    this.details.set(null);
    this.compared.set(null);
    this.message.set('');
    this.error.set('');
  }

  private forget(id: string): void {
    this.rows.update((rows) => rows.filter((row) => row.id !== id));
    this.selected.update((ids) => ids.filter((item) => item !== id));
    if (this.details()?.id === id) this.details.set(null);
    const pair = this.compared();
    if (pair && [pair.first.id, pair.second.id].includes(id)) this.compared.set(null);
  }

  private async run(name: string, work: () => Promise<void>): Promise<void> {
    if (this.busy()) return;
    this.busy.set(name);
    this.message.set('');
    this.duplicate.set(false);
    this.error.set('');
    this.expired.set(false);
    try {
      await work();
    } catch (error) {
      this.fail(error);
      // Deleted in another window: show the list as it is now.
      if (error instanceof HttpErrorResponse && error.error?.code === 'ESTIMATE_NOT_FOUND') {
        this.selected.set([]);
        this.details.set(null);
        this.compared.set(null);
        const reason = this.error();
        await this.load();
        this.error.set(reason);
      }
    } finally {
      this.busy.set('');
    }
  }

  private fail(error: unknown): void {
    this.error.set(seasonProblem(error));
    this.expired.set(error instanceof HttpErrorResponse && error.status === 401);
  }
}
