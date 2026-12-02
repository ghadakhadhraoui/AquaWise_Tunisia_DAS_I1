import { Component, DestroyRef, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { CROP_NAMES, CropName } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { Card, Heading } from '../shared/presentation';

@Component({ imports: [ReactiveFormsModule, Card, Heading], templateUrl: './leaf.html' })
export class LeafPage {
  readonly crops = CROP_NAMES;
  readonly crop = new FormControl<CropName>(inject(DemoStore).plot()?.crop ?? 'Tomato', { nonNullable: true });
  readonly image = signal<string | null>(null);
  readonly message = signal('');
  private objectUrl: string | null = null;

  constructor() { inject(DestroyRef).onDestroy(() => this.release()); }

  preview(file: File | undefined): void {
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
