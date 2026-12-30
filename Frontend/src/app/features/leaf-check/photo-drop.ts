import {
  afterNextRender,
  Component,
  DestroyRef,
  ElementRef,
  inject,
  Injector,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { Icon } from '../../shared/icon';

const TYPES = ['image/jpeg', 'image/png', 'image/webp'];
const MEGABYTE = 1024 * 1024;

/**
 * One photo, by drag and drop or from the file window. After a valid choice the zone becomes a preview with a
 * remove button, as in the single-file uploader of IBM Carbon. The server checks the photo again.
 */
@Component({
  selector: 'aw-photo-drop',
  imports: [Icon],
  template: `
    @if (photo(); as chosen) {
      <figure>
        <img
          [src]="url()"
          [alt]="'Your photo ' + chosen.name"
          (load)="measure($event)"
          (error)="unreadable()"
        />
        <figcaption>
          <span class="name" [title]="chosen.name">{{ chosen.name }}</span>
          <small>{{ size(chosen.size) }}</small>
          <button
            #remove
            type="button"
            class="btn quiet small"
            [disabled]="busy()"
            (click)="clear()"
          >
            Remove
          </button>
        </figcaption>
      </figure>
    } @else {
      <label
        class="zone"
        [class.over]="over()"
        (dragover)="$event.preventDefault(); over.set(true)"
        (dragleave)="over.set(false)"
        (drop)="drop($event)"
      >
        <input
          #file
          class="visually-hidden"
          type="file"
          accept="image/jpeg,image/png,image/webp"
          aria-describedby="photo-limits"
          (change)="take(file.files); file.value = ''"
        />
        <aw-icon name="leaf" [size]="24" />
        <span><strong>Choose a photo</strong> or drop it here</span>
        <small id="photo-limits">JPEG, PNG or WebP, up to 5 MB and 16 megapixels</small>
      </label>
    }
    @if (error()) {
      <p class="notice bad" role="alert">{{ error() }}</p>
    }
  `,
  styles: `
    :host {
      display: grid;
      gap: 10px;
    }
    .zone {
      position: relative; /* Keeps the hidden file input inside. */
      display: grid;
      justify-items: center;
      align-content: center;
      gap: 6px;
      min-height: 220px;
      padding: 24px;
      border: 1px dashed var(--border-strong);
      border-radius: var(--radius);
      background: var(--surface-2);
      color: var(--text-2);
      text-align: center;
      cursor: pointer;
    }
    .zone aw-icon {
      margin-bottom: 4px;
      color: var(--accent);
    }
    .zone strong {
      color: var(--accent);
    }
    .zone:hover,
    .zone.over {
      border-color: var(--accent);
    }
    .zone.over {
      border-style: solid;
      background: var(--accent-soft);
    }
    .zone:focus-within {
      outline: 2px solid var(--focus);
      outline-offset: 2px;
    }
    figure {
      margin: 0;
      overflow: hidden;
      border: 1px solid var(--border);
      border-radius: var(--radius);
    }
    img {
      display: block;
      width: 100%;
      height: 300px;
      background: var(--surface-2);
      object-fit: contain;
    }
    figcaption {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 6px 6px 6px 12px;
      border-top: 1px solid var(--border);
    }
    .name {
      overflow: hidden;
      color: var(--text);
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    small {
      flex: none;
    }
    .btn {
      margin-left: auto;
    }
  `,
})
export class PhotoDrop {
  readonly busy = input(false);
  /** The valid photo, or null when there is none. */
  readonly chosen = output<File | null>();
  readonly photo = signal<File | null>(null);
  readonly url = signal('');
  readonly error = signal('');
  readonly over = signal(false);
  private readonly file = viewChild<ElementRef<HTMLInputElement>>('file');
  private readonly remove = viewChild<ElementRef<HTMLButtonElement>>('remove');
  private readonly injector = inject(Injector);

  constructor() {
    inject(DestroyRef).onDestroy(() => URL.revokeObjectURL(this.url()));
  }

  size(bytes: number): string {
    return bytes < MEGABYTE / 10
      ? Math.ceil(bytes / 1024) + ' kB'
      : (bytes / MEGABYTE).toFixed(1) + ' MB';
  }

  drop(event: DragEvent): void {
    event.preventDefault();
    this.over.set(false);
    this.take(event.dataTransfer?.files ?? null);
  }

  take(files: FileList | File[] | null): void {
    if (!files?.length) return;
    if (files.length > 1) return this.refuse('Choose one photo at a time.');
    const file = files[0];
    if (!TYPES.includes(file.type))
      return this.refuse('This file is not a JPEG, PNG or WebP photo. Choose another file.');
    if (file.size > 5 * MEGABYTE)
      return this.refuse(
        'This photo is larger than 5 MB. Choose a smaller one, or reduce it first.',
      );
    this.error.set('');
    this.url.set(URL.createObjectURL(file));
    this.photo.set(file);
    this.chosen.emit(file);
    this.focus(() => this.remove());
  }

  measure(event: Event): void {
    const image = event.target as HTMLImageElement;
    if (image.naturalWidth * image.naturalHeight > 16_000_000)
      this.refuse(
        'This photo has more than 16 megapixels. Choose a smaller one, or reduce it first.',
      );
  }

  unreadable(): void {
    this.refuse('This file cannot be opened as a photo. Choose another file.');
  }

  clear(): void {
    this.release();
    this.error.set('');
    this.focus(() => this.file());
  }

  private refuse(reason: string): void {
    this.release();
    this.error.set(reason);
  }

  private release(): void {
    URL.revokeObjectURL(this.url());
    this.url.set('');
    this.photo.set(null);
    this.chosen.emit(null);
  }

  /** The element that had the focus is gone, so its replacement receives it. */
  private focus(target: () => ElementRef<HTMLElement> | undefined): void {
    afterNextRender(() => target()?.nativeElement.focus(), { injector: this.injector });
  }
}
