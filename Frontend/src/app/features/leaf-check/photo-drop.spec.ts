import { TestBed } from '@angular/core/testing';
import { PhotoDrop } from './photo-drop';

describe('PhotoDrop', () => {
  function start() {
    URL.createObjectURL = () => 'blob:photo';
    URL.revokeObjectURL = () => {};
    const view = TestBed.createComponent(PhotoDrop);
    const chosen: (string | null)[] = [];
    view.componentInstance.chosen.subscribe((file) => chosen.push(file?.name ?? null));
    view.detectChanges();
    return { view, chosen, page: view.nativeElement as HTMLElement };
  }
  const file = (name: string, type: string, size = 10) => {
    const made = new File(['x'], name, { type });
    Object.defineProperty(made, 'size', { value: size });
    return made;
  };

  it('replaces the zone by a preview, and brings it back after Remove', () => {
    const { view, chosen, page } = start();
    view.componentInstance.take([file('leaf.jpg', 'image/jpeg')]);
    view.detectChanges();
    expect(page.querySelector('.zone')).toBeNull();
    expect(page.querySelector('img')?.alt).toBe('Your photo leaf.jpg');
    page.querySelector<HTMLButtonElement>('button')!.click();
    view.detectChanges();
    expect(page.querySelector('input[type=file]')).not.toBeNull();
    expect(chosen).toEqual(['leaf.jpg', null]);
  });

  it('explains why a file is refused', () => {
    const { view, chosen, page } = start();
    const message = (files: File[]) => {
      view.componentInstance.take(files);
      view.detectChanges();
      return page.querySelector('[role=alert]')?.textContent ?? '';
    };
    expect(message([file('notes.pdf', 'application/pdf')])).toContain('not a JPEG, PNG or WebP');
    expect(message([file('big.jpg', 'image/jpeg', 5 * 1024 * 1024 + 1)])).toContain('5 MB');
    expect(message([file('a.jpg', 'image/jpeg'), file('b.jpg', 'image/jpeg')])).toContain(
      'one photo',
    );
    expect(chosen.every((name) => name === null)).toBe(true);
  });
});
