import { TestBed } from '@angular/core/testing';
import { Tabs } from './tabs';

describe('Tabs', () => {
  it('has one tab stop and moves with the arrow keys, around the ends', () => {
    const view = TestBed.createComponent(Tabs);
    const chosen: string[] = [];
    view.componentRef.setInput('label', 'Sections');
    view.componentRef.setInput('tabs', [
      { id: 'a', label: 'A' },
      { id: 'b', label: 'B', count: 3 },
      { id: 'c', label: 'C' },
    ]);
    view.componentRef.setInput('selected', 'a');
    view.componentInstance.chosen.subscribe((id) => chosen.push(id));
    view.detectChanges();
    const page: HTMLElement = view.nativeElement;
    expect(
      [...page.querySelectorAll('[role=tab]')].map((tab) => tab.getAttribute('tabindex')),
    ).toEqual(['0', '-1', '-1']);
    expect(page.querySelector('[aria-selected=true]')?.getAttribute('aria-controls')).toBe(
      'panel-a',
    );
    const press = (key: string) =>
      page.querySelector('[role=tablist]')!.dispatchEvent(new KeyboardEvent('keydown', { key }));
    press('ArrowRight');
    press('ArrowLeft');
    press('End');
    press('x');
    expect(chosen).toEqual(['b', 'c', 'c']);
  });
});
