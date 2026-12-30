import {
  Component,
  effect,
  ElementRef,
  inject,
  Injectable,
  signal,
  viewChild,
} from '@angular/core';

export interface Question {
  title: string;
  text: string;
  /** The button that does it, for example "Delete plan". */
  action: string;
  danger?: boolean;
}

/** Asks before an important action. It replaces window.confirm(), which cannot follow the theme. */
@Injectable({ providedIn: 'root' })
export class ConfirmService {
  readonly question = signal<Question | null>(null);
  private answer: (yes: boolean) => void = () => {};

  ask(question: Question): Promise<boolean> {
    this.reply(false); // A new question cancels the previous one.
    this.question.set(question);
    return new Promise((done) => (this.answer = done));
  }

  reply(yes: boolean): void {
    const answer = this.answer;
    this.answer = () => {};
    this.question.set(null);
    answer(yes);
  }
}

/** Placed once, in app.ts. The native <dialog> keeps the focus inside, closes with Escape and restores the focus. */
@Component({
  selector: 'aw-confirm',
  template: `
    <dialog
      #dialog
      aria-labelledby="confirm-title"
      (cancel)="$event.preventDefault(); confirm.reply(false)"
    >
      @if (confirm.question(); as question) {
        <h2 id="confirm-title">{{ question.title }}</h2>
        <p>{{ question.text }}</p>
        <div class="actions">
          <button type="button" class="btn" (click)="confirm.reply(false)">Cancel</button>
          <button
            type="button"
            class="btn"
            [class.primary]="!question.danger"
            [class.solid-danger]="question.danger"
            (click)="confirm.reply(true)"
          >
            {{ question.action }}
          </button>
        </div>
      }
    </dialog>
  `,
  styles: `
    dialog {
      width: min(420px, calc(100vw - 32px));
      padding: 20px;
      border: 1px solid var(--border-strong);
      border-radius: var(--radius);
      background: var(--surface);
      color: var(--text);
      box-shadow: var(--shadow-pop);
    }
    dialog::backdrop {
      background: var(--scrim);
    }
    p {
      margin: 6px 0 18px;
    }
    .actions {
      justify-content: flex-end;
    }
  `,
})
export class ConfirmDialog {
  readonly confirm = inject(ConfirmService);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    effect(() => {
      const dialog = this.dialog().nativeElement;
      if (this.confirm.question()) {
        if (!dialog.open) dialog.showModal();
      } else if (dialog.open) dialog.close();
    });
  }
}
