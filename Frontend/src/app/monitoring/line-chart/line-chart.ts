import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';
import { formatClock } from '../format';

/** One real sample. `v` is null when the sample could not be read: drawn as a gap, never as 0. */
export interface ChartPoint {
  readonly t: number;
  readonly v: number | null;
}

const WIDTH = 600;
const HEIGHT = 150;
const TOP_PADDING = 8;

/** Lightweight live line chart drawn with native SVG; no chart library needed. */
@Component({
  selector: 'app-line-chart',
  templateUrl: './line-chart.html',
  styleUrl: './line-chart.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LineChart {
  readonly label = input.required<string>();
  readonly points = input.required<readonly ChartPoint[]>();
  readonly format = input.required<(value: number) => string>();
  /** Explains where the values come from, shown under the title. */
  readonly source = input<string>('');
  /** Fixed top of the y axis (e.g. a known maximum). */
  readonly fixedMax = input<number | null>(null);
  /** Smallest top of the y axis when auto-scaling, so tiny values are not exaggerated. */
  readonly floorMax = input<number>(1);
  readonly tone = input<'teal' | 'water' | 'amber' | 'violet'>('teal');

  readonly width = WIDTH;
  readonly height = HEIGHT;
  readonly formatClock = formatClock;
  readonly hoverIndex = signal<number | null>(null);

  private readonly values = computed(() =>
    this.points()
      .map((p) => p.v)
      .filter((v): v is number => v !== null),
  );

  readonly yMax = computed(() => {
    const fixed = this.fixedMax();
    if (fixed !== null && fixed > 0) return fixed;
    const max = Math.max(...this.values(), 0);
    return Math.max(max * 1.2, this.floorMax());
  });

  private readonly timeRange = computed(() => {
    const points = this.points();
    const start = points[0]?.t ?? 0;
    const end = points.at(-1)?.t ?? start;
    return { start, end, span: Math.max(end - start, 1) };
  });

  readonly latest = computed(() => this.points().at(-1) ?? null);
  readonly stats = computed(() => {
    const values = this.values();
    return values.length ? { min: Math.min(...values), max: Math.max(...values) } : null;
  });

  readonly geometry = computed(() => {
    const points = this.points();
    const { start, span } = this.timeRange();
    const yMax = this.yMax();
    const x = (t: number) => ((t - start) / span) * WIDTH;
    const y = (v: number) => HEIGHT - (Math.min(v, yMax) / yMax) * (HEIGHT - TOP_PADDING);

    // Split into continuous segments so failed samples become visible gaps.
    const segments: { x: number; y: number }[][] = [];
    let current: { x: number; y: number }[] = [];
    const gaps: number[] = [];
    for (const point of points) {
      if (point.v === null) {
        gaps.push(x(point.t));
        if (current.length) segments.push(current);
        current = [];
      } else {
        current.push({ x: x(point.t), y: y(point.v) });
      }
    }
    if (current.length) segments.push(current);

    const toLine = (segment: { x: number; y: number }[]) =>
      segment.length === 1
        ? `M${segment[0].x},${segment[0].y}h0.01`
        : segment.map((p, i) => `${i ? 'L' : 'M'}${p.x.toFixed(1)},${p.y.toFixed(1)}`).join('');
    const line = segments.map(toLine).join('');
    const area = segments
      .filter((s) => s.length > 1)
      .map(
        (s) => `${toLine(s)}L${s.at(-1)!.x.toFixed(1)},${HEIGHT}L${s[0].x.toFixed(1)},${HEIGHT}Z`,
      )
      .join('');
    return { line, area, gaps, x, y };
  });

  readonly hovered = computed(() => {
    const index = this.hoverIndex();
    const point = index === null ? null : this.points()[index];
    if (!point) return null;
    const { x } = this.geometry();
    return { point, leftPercent: (x(point.t) / WIDTH) * 100 };
  });

  readonly summary = computed(() => {
    const latest = this.latest();
    const stats = this.stats();
    const fmt = this.format();
    if (!latest) return `${this.label()}: no samples yet`;
    const now = latest.v === null ? 'latest sample failed' : `latest ${fmt(latest.v)}`;
    const range = stats ? `, minimum ${fmt(stats.min)}, maximum ${fmt(stats.max)}` : '';
    return `${this.label()}: ${this.points().length} samples, ${now}${range}`;
  });

  onPointerMove(event: PointerEvent): void {
    const points = this.points();
    if (points.length === 0) return;
    const rect = (event.currentTarget as Element).getBoundingClientRect();
    const fraction = Math.min(Math.max((event.clientX - rect.left) / rect.width, 0), 1);
    const { start, span } = this.timeRange();
    const target = start + fraction * span;
    let best = 0;
    points.forEach((p, i) => {
      if (Math.abs(p.t - target) < Math.abs(points[best].t - target)) best = i;
    });
    this.hoverIndex.set(best);
  }
}
