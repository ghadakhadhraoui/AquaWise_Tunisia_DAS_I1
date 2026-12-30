import { Component, computed, ElementRef, input, signal, viewChild } from '@angular/core';

export interface BarSeries {
  name: string;
  color: string;
  /** One value per group. null means unknown: no bar is drawn, and it is never shown as 0. */
  values: readonly (number | null)[];
}
export interface BarGroup {
  label: string;
  /** Small second line, for example "18 of 28 days". */
  note?: string;
}

/** The smallest round axis (1, 2, 2.5 or 5 × 10ⁿ per step) that contains the highest value. */
export function axisTicks(highest: number, steps = 4): number[] {
  if (!(highest > 0)) return [0, 1];
  const rough = highest / steps;
  const power = 10 ** Math.floor(Math.log10(rough));
  const step = [1, 2, 2.5, 5, 10].map((n) => n * power).find((n) => n >= rough * 0.999999)!;
  const count = Math.ceil(highest / step - 1e-9);
  return Array.from({ length: count + 1 }, (_, i) => Number((i * step).toPrecision(12)));
}

/** Grouped bars from zero, drawn with HTML and CSS. The caller also shows the same numbers in a table. */
@Component({
  selector: 'aw-bar-chart',
  templateUrl: './bar-chart.html',
  styleUrl: './bar-chart.css',
})
export class BarChart {
  readonly title = input.required<string>();
  readonly unit = input.required<string>();
  readonly groups = input.required<readonly BarGroup[]>();
  readonly series = input.required<readonly BarSeries[]>();

  private readonly scroller = viewChild.required<ElementRef<HTMLElement>>('scroller');
  readonly active = signal<{ index: number; left: number } | null>(null);

  readonly ticks = computed(() =>
    axisTicks(
      Math.max(0, ...this.series().flatMap((series) => series.values.map((value) => value ?? 0))),
    ),
  );
  readonly top = computed(() => this.ticks().at(-1)!);

  percent(value: number): number {
    return (value / this.top()) * 100;
  }

  text(value: number | null): string {
    return value == null
      ? 'Unknown'
      : `${value.toLocaleString('en', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} ${this.unit()}`;
  }

  tick(value: number): string {
    return value.toLocaleString('en');
  }

  /** The same content as the tooltip, for a screen reader. */
  spoken(index: number): string {
    const group = this.groups()[index];
    const values = this.series().map(
      (series) => `${series.name} ${this.text(series.values[index])}`,
    );
    return `${group.label}${group.note ? ', ' + group.note : ''}: ${values.join(', ')}`;
  }

  show(index: number, event: Event): void {
    const group = event.currentTarget as HTMLElement;
    const box = this.scroller().nativeElement;
    const center = group.offsetLeft + group.offsetWidth / 2 - box.scrollLeft;
    this.active.set({
      index,
      left: Math.min(Math.max(center, 95), Math.max(box.clientWidth - 95, 95)),
    });
  }

  hide(): void {
    this.active.set(null);
  }
}
