import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { chosenPlot, loadPlots, Plot, problem, selectPlot } from '../core/farm-api';
import { cropName, LeafApi, LeafCheck, SUGGESTION_CROPS, whyNoSuggestion } from '../core/leaf-api';
import { account } from '../core/login';
import { Card, Heading } from '../shared/presentation';
import { SignIn } from '../shared/sign-in';
import { ColourBar } from './leaf-check/colour-bar';
import { LeafSuggestion } from './leaf-check/leaf-suggestion';
import { PhotoDrop } from './leaf-check/photo-drop';

@Component({
  imports: [
    FormsModule,
    RouterLink,
    DatePipe,
    DecimalPipe,
    Card,
    Heading,
    SignIn,
    PhotoDrop,
    ColourBar,
    LeafSuggestion,
  ],
  templateUrl: './leaf.html',
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: 20px;
    }
    .columns {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 440px), 1fr));
      gap: 20px;
      align-items: start;
    }
    .option {
      display: grid;
      gap: 3px;
    }
    .option small {
      padding-left: 25px;
    }
    .btn.primary {
      justify-self: start;
    }
    .divider {
      width: 100%;
      margin: 0;
    }
    .hint {
      margin-top: 12px;
      color: var(--text-3);
      font-size: 13px;
    }
  `,
})
export class LeafPage {
  readonly account = account;
  readonly cropName = cropName;
  readonly whyNoSuggestion = whyNoSuggestion;
  private readonly http = inject(HttpClient);
  private readonly api = inject(LeafApi);

  readonly plots = signal<Plot[]>([]);
  readonly crops = signal<string[]>([]);
  readonly loaded = signal(false);
  readonly plotId = signal('');
  readonly crop = signal('');
  readonly photo = signal<File | null>(null);
  /** Off until the farmer asks for it. */
  readonly suggestion = signal(false);

  readonly progress = signal('');
  readonly error = signal('');
  readonly result = signal<LeafCheck | null>(null);
  readonly history = signal<LeafCheck[]>([]);
  readonly historyError = signal('');
  private readonly resultCard = viewChild('resultCard', { read: ElementRef });

  constructor() {
    if (account()) void this.load();
  }

  private async load(): Promise<void> {
    try {
      const [plots, crops] = await Promise.all([
        loadPlots(this.http),
        firstValueFrom(this.http.get<{ code: string | null }[]>('/api/ms3/api/v1/crops')),
      ]);
      this.plots.set(plots);
      this.crops.set(crops.flatMap((row) => (row.code ? [row.code] : [])));
      this.plotId.set(chosenPlot(plots));
      await this.readHistory();
    } catch (error) {
      this.fail(error);
    } finally {
      this.loaded.set(true);
    }
  }

  canSuggest(): boolean {
    return SUGGESTION_CROPS.includes(this.crop());
  }

  choosePlot(id: string): void {
    this.plotId.set(id);
    selectPlot(id);
    this.changed();
    void this.readHistory();
  }

  /** A result belongs to one photo, plot and crop. It disappears when one of them changes. */
  changed(): void {
    this.result.set(null);
    this.error.set('');
  }

  async check(): Promise<void> {
    const photo = this.photo();
    if (!photo || !this.crop() || !this.plotId() || this.progress()) return;
    const withSuggestion = this.suggestion() && this.canSuggest();
    this.changed();
    this.progress.set('Sending the photo…');
    try {
      this.result.set(
        await this.api.check(photo, this.plotId(), this.crop(), withSuggestion, () =>
          this.progress.set(
            withSuggestion
              ? 'Measuring the colours and comparing the leaf…'
              : 'Measuring the colours…',
          ),
        ),
      );
      await this.readHistory();
    } catch (error) {
      this.fail(error);
    } finally {
      this.progress.set('');
      // On a phone the result is below the form: show it as soon as it is drawn.
      setTimeout(() => this.resultCard()?.nativeElement.scrollIntoView?.({ block: 'nearest' }));
    }
  }

  private async readHistory(): Promise<void> {
    const plotId = this.plotId();
    this.history.set([]);
    this.historyError.set('');
    if (!plotId) return;
    try {
      const checks = await this.api.history(plotId);
      if (plotId === this.plotId()) this.history.set(checks);
    } catch (error) {
      this.historyError.set(problem(error));
    }
  }

  private fail(error: unknown): void {
    if (error instanceof HttpErrorResponse && error.status === 401) account.set('');
    this.error.set(problem(error));
  }
}
