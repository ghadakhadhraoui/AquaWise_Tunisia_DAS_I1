import { chosenPlot, selectPlot } from '../core/farm-api';
import { HttpClient } from '@angular/common/http';
import { account } from '../core/login';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { loadPlots, Plot } from '../core/farm-api';
import { Card, Heading } from '../shared/presentation';
import { SignIn } from '../shared/sign-in';
import { TitleCasePipe } from '@angular/common';

@Component({
  imports: [ReactiveFormsModule, Card, Heading, RouterLink, SignIn, TitleCasePipe],
  templateUrl: './leaf.html',
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: 20px;
    }
    .columns {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 320px), 1fr));
      gap: 20px;
      align-items: start;
    }
    .btn {
      justify-self: start;
    }
    img {
      display: block;
      max-width: 100%;
      max-height: 300px;
      margin-bottom: 16px;
      border-radius: var(--radius-s);
    }
    .stats {
      margin-bottom: 14px;
    }
  `,
})
export class LeafPage {
  readonly account = account;
  readonly result = signal('');
  readonly colours = signal<{ green: number; yellow?: number; brown?: number } | null>(null);
  readonly busy = signal(false);
  private http = inject(HttpClient);
  private file?: File;
  screen() {
    if (!this.file || this.busy() || !this.plot.value || !this.crop.value) return;
    selectPlot(this.plot.value);
    const body = new FormData();
    body.append('file', this.file);
    body.append('plotId', this.plot.value);
    body.append('cropCode', this.crop.value.toUpperCase().replaceAll(' ', '_'));
    this.busy.set(true);
    this.http
      .post<{
        status: string;
        message: string;
        greenPercent?: number;
        yellowPercent?: number;
        brownPercent?: number;
      }>('/api/ms6/api/v1/leaf-checks', body)
      .subscribe({
        next: (r) => {
          this.colours.set(
            r.greenPercent == null
              ? null
              : { green: r.greenPercent, yellow: r.yellowPercent, brown: r.brownPercent },
          );
          this.result.set(
            (r.status === 'UNCERTAIN'
              ? 'Uncertain. '
              : r.status.replaceAll('_', ' ').toLowerCase() + '. ') + r.message,
          );
          this.busy.set(false);
        },
        error: (e) => {
          this.busy.set(false);
          this.result.set(
            e.error?.detail ?? 'Screening unavailable. Check your farmer session and file size.',
          );
        },
      });
  }
  readonly crops = signal<string[]>([]);
  readonly plots = signal<Plot[]>([]);
  readonly plot = new FormControl('', { nonNullable: true });
  readonly crop = new FormControl('', { nonNullable: true });
  readonly image = signal<string | null>(null);
  readonly message = signal('');
  private objectUrl: string | null = null;

  constructor() {
    inject(DestroyRef).onDestroy(() => this.release());
    if (account())
      this.http.get<{ code: string | null }[]>('/api/ms3/api/v1/crops').subscribe({
        next: (rows) => this.crops.set(rows.flatMap((row) => (row.code ? [row.code] : []))),
        error: () => this.result.set('Cannot load the crop catalogue.'),
      });
    if (account())
      loadPlots(this.http).then(
        (plots) => {
          this.plots.set(plots);
          this.plot.setValue(chosenPlot(plots));
        },
        () => this.result.set('Your plots could not be loaded. Sign in again.'),
      );
  }

  preview(file: File | undefined): void {
    this.file = file;
    this.result.set('');
    this.colours.set(null);
    this.release();
    this.image.set(null);
    if (!file) {
      this.message.set('');
      return;
    }
    if (
      !['image/jpeg', 'image/png', 'image/webp'].includes(file.type) ||
      file.size > 5 * 1024 * 1024
    ) {
      this.file = undefined;
      this.message.set('Choose a supported image file.');
      return;
    }
    this.objectUrl = URL.createObjectURL(file);
    this.message.set('Loading image…');
    this.image.set(this.objectUrl);
  }

  loaded(): void {
    this.message.set('');
  }

  failed(): void {
    this.image.set(null);
    this.release();
    this.message.set('Unable to preview this image.');
  }

  private release(): void {
    if (this.objectUrl) URL.revokeObjectURL(this.objectUrl);
    this.objectUrl = null;
  }
}
