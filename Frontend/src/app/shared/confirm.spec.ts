import { TestBed } from '@angular/core/testing';
import { ConfirmDialog, ConfirmService } from './confirm';

describe('ConfirmDialog', () => {
  it('answers yes only after the action button, and no after Cancel or Escape', async () => {
    // jsdom does not implement modal dialogs.
    HTMLDialogElement.prototype.showModal = function () {
      this.open = true;
    };
    HTMLDialogElement.prototype.close = function () {
      this.open = false;
    };
    const view = TestBed.createComponent(ConfirmDialog);
    const service = TestBed.inject(ConfirmService);
    const page: HTMLElement = view.nativeElement;
    const ask = () => {
      const answer = service.ask({
        title: 'Delete this plan?',
        text: 'It is removed.',
        action: 'Delete plan',
        danger: true,
      });
      view.detectChanges();
      return answer;
    };
    let answer = ask();
    expect(page.querySelector('dialog')!.open).toBe(true);
    expect(page.textContent).toContain('Delete this plan?');
    page.querySelectorAll('button')[1].click();
    expect(await answer).toBe(true);
    view.detectChanges();
    expect(page.querySelector('dialog')!.open).toBe(false);

    answer = ask();
    page.querySelectorAll('button')[0].click();
    expect(await answer).toBe(false);
    answer = ask();
    page.querySelector('dialog')!.dispatchEvent(new Event('cancel', { cancelable: true }));
    expect(await answer).toBe(false);
  });
});
