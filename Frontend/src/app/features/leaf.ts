import { HttpClient } from '@angular/common/http';
import { account, signIn } from '../core/login';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { loadPlots, Plot } from '../core/farm-api';
import { CROP_NAMES, CropName } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { Card, Heading } from '../shared/presentation';

@Component({ imports: [ReactiveFormsModule, Card, Heading, RouterLink], templateUrl: './leaf.html' })
export class LeafPage {
  readonly account = account;
  readonly signIn = signIn;
  readonly result = signal('');
  readonly busy = signal(false);
  private http = inject(HttpClient);
  private file?: File;
  screen() {
    if (!this.file || this.busy() || !this.plot.value) return;
    const body = new FormData();
    body.append('file', this.file);
    body.append('plotId', this.plot.value);
    body.append('cropCode', this.crop.value.toUpperCase().replaceAll(' ', '_'));
    this.busy.set(true);
    this.http.post<{message:string;greenPercent?:number;yellowPercent?:number;brownPercent?:number}>('/api/ms6/api/v1/leaf-checks', body)
      .subscribe({
        next: r => {
          this.result.set((r.greenPercent == null ? '' : `Green ${r.greenPercent}% · Yellow ${r.yellowPercent}% · Brown ${r.brownPercent}%. `) + r.message);
          this.busy.set(false);
        },
        error: e => {
          this.busy.set(false);
          this.result.set(e.error?.detail ?? 'Screening unavailable. Check your farmer session and file size.');
        }
      });
  }
  readonly crops = CROP_NAMES;
  readonly plots = signal<Plot[]>([]);
  readonly plot = new FormControl('', { nonNullable: true });
  readonly crop = new FormControl<CropName>(inject(DemoStore).plot()?.crop ?? 'Tomato', { nonNullable: true });
  readonly image = signal<string | null>(null);
  readonly message = signal('');
  private objectUrl: string | null = null;

  constructor() {
    inject(DestroyRef).onDestroy(() => this.release());
    if (account()) loadPlots(this.http).then(plots => { this.plots.set(plots); this.plot.setValue(plots[0]?.id ?? ''); },
      () => this.result.set('Your plots could not be loaded. Sign in again or check MS1.'));
  }

  preview(file: File | undefined): void {
    this.file = file;
    this.result.set("");
    this.release();
    this.image.set(null);
    if (!file) { this.message.set(''); return; }
    if (!file.type.startsWith('image/')) { this.message.set('Choose a supported image file.'); return; }
    this.objectUrl = URL.createObjectURL(file);
    this.message.set('Loading image…');
    this.image.set(this.objectUrl);
  }

  loaded(): void { this.message.set(''); }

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
