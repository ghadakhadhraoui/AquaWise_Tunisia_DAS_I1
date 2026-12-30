import { ComponentFixture, TestBed } from '@angular/core/testing';
import { axisTicks, BarChart } from './bar-chart';

describe('axisTicks', () => {
  it('gives a round axis from zero that contains the highest value', () => {
    expect(axisTicks(501.92)).toEqual([0, 200, 400, 600]);
    expect(axisTicks(100)).toEqual([0, 25, 50, 75, 100]);
    expect(axisTicks(0.37)).toEqual([0, 0.1, 0.2, 0.3, 0.4]);
    expect(axisTicks(0)).toEqual([0, 1]);
  });
});

describe('BarChart', () => {
  let chart: ComponentFixture<BarChart>;
  let page: HTMLElement;

  beforeEach(() => {
    chart = TestBed.createComponent(BarChart);
    chart.componentRef.setInput('title', 'Demand');
    chart.componentRef.setInput('unit', 'm³');
    chart.componentRef.setInput('groups', [
      { label: 'Jan 2027' },
      { label: 'Feb 2027', note: '18 of 28 days' },
    ]);
    chart.componentRef.setInput('series', [
      { name: 'Low', color: '#5aa7d0', values: [200, null] },
      { name: 'High', color: '#071f35', values: [400, 0] },
    ]);
    chart.detectChanges();
    page = chart.nativeElement;
  });

  it('draws heights in proportion to the values', () => {
    const heights = [...page.querySelectorAll<HTMLElement>('.column')].map(
      (bar) => bar.style.height,
    );
    expect(heights).toEqual(['50%', '100%']);
  });

  it('never draws an unknown value as zero', () => {
    expect([...page.querySelectorAll('.no-value')].map((item) => item.textContent)).toEqual([
      '?',
      '0',
    ]);
    expect(page.querySelectorAll('.cluster')[1].getAttribute('aria-label')).toBe(
      'Feb 2027, 18 of 28 days: Low Unknown, High 0.00 m³',
    );
  });

  it('shows every series of the month on hover and on keyboard focus', () => {
    const group = page.querySelector<HTMLElement>('.cluster')!;
    group.dispatchEvent(new Event('focus'));
    chart.detectChanges();
    expect(page.querySelector('.readout-tip')?.textContent).toContain('200.00 m³');
    expect(page.querySelector('.readout-tip')?.textContent).toContain('400.00 m³');
    group.dispatchEvent(new Event('blur'));
    chart.detectChanges();
    expect(page.querySelector('.readout-tip')).toBeNull();
  });
});
