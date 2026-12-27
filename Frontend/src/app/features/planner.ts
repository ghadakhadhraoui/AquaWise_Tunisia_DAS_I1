import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, computed, effect, inject, signal, untracked } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { map, Subscription, TimeoutError } from 'rxjs';
import { CROPS, Estimate, Plot, SAMPLE_DAY, displayDate, estimate, format, periodDays, totalGross, volume } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { WaterApi } from '../core/water-api';
import { Icon } from '../shared/icon';
import { Card, DemandChart, Heading, WorkspaceEmpty } from '../shared/presentation';

function numeric(min: number, max = Infinity, optional = false): ValidatorFn {
  return control => {
    const value = control.value;
    if (value === null || value === '') return optional ? null : { required: true };
    return Number.isFinite(value) && value >= min && value <= max ? null : { range: true };
  };
}

type Result =
  | { kind: 'idle' | 'loading' }
  | { kind: 'error'; message: string }
  | { kind: 'ready'; value: Estimate };

@Component({
  imports: [ReactiveFormsModule, Card, DemandChart, Heading, Icon, WorkspaceEmpty],
  templateUrl: './planner.html',
})
export class Planner {
  readonly store = inject(DemoStore);
  private readonly api = inject(WaterApi);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly destroy = inject(DestroyRef);
  private request?: Subscription;
  private plot: Plot | undefined;
  readonly submitted = signal(false);
  readonly source = signal<'gateway' | 'offline'>('gateway');
  readonly result = signal<Result>({ kind: 'idle' });
  readonly weekly = toSignal(this.route.queryParamMap.pipe(map(params => params.get('mode') === 'weekly')),
    { initialValue: this.route.snapshot.queryParamMap.get('mode') === 'weekly' });

  readonly form = new FormGroup({
    area: new FormControl<number | null>(null, numeric(Number.MIN_VALUE)),
    et0: new FormControl<number | null>(6, numeric(0)),
    kc: new FormControl<number | null>(1, numeric(0)),
    efficiency: new FormControl<number | null>(null, numeric(Number.MIN_VALUE, 100, true)),
  });
  readonly fields = [
    { key: 'area', label: 'Plot area (m²)', message: 'Use an area greater than zero.' },
    { key: 'et0', label: 'Reference ET₀ (mm/day)', message: 'Enter zero or a positive ET₀.' },
    { key: 'kc', label: 'Crop coefficient (Kc)', message: 'Enter zero or a positive coefficient.' },
    { key: 'efficiency', label: 'Irrigation efficiency (%)', message: 'Enter an efficiency above 0 and up to 100%.' },
  ] as const;
  readonly start = new FormControl(SAMPLE_DAY, { nonNullable: true, validators: [Validators.required] });
  readonly length = new FormControl(7, { nonNullable: true });
  readonly periods = [1, 2, 3, 4, 5, 6, 7];
  private readonly startValue = toSignal(this.start.valueChanges, { initialValue: SAMPLE_DAY });
  private readonly lengthValue = toSignal(this.length.valueChanges, { initialValue: 7 });
  readonly days = computed(() => periodDays(this.store.plot(), this.startValue(), this.lengthValue()));
  readonly total = computed(() => totalGross(this.days()));
  readonly format = format;
  readonly volume = volume;
  readonly date = displayDate;

  constructor() {
    this.form.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.request?.unsubscribe();
      this.result.set({ kind: 'idle' });
    });
    effect(() => {
      const plot = this.store.plot();
      const weekly = this.weekly();
      untracked(() => {
        if (this.plot !== plot) {
          this.plot = plot;
          this.submitted.set(false);
          this.form.reset({ area: plot?.area ?? null, et0: 6,
            kc: plot?.crop ? CROPS[plot.crop].kc : 1, efficiency: plot?.efficiency ?? null });
        }
        if (weekly) this.request?.unsubscribe();
        if (plot && !weekly && this.form.valid && (this.source() === 'offline' || this.form.controls.efficiency.value !== null)) {
          this.calculate(false);
        }
      });
    });
  }

  mode(weekly: boolean): void {
    void this.router.navigate([], { relativeTo: this.route, queryParams: { mode: weekly ? 'weekly' : null } });
  }

  useSource(value: string): void {
    this.source.set(value === 'offline' ? 'offline' : 'gateway');
    this.calculate(false);
  }

  invalid(key: keyof typeof this.form.controls): boolean {
    const field = this.form.controls[key];
    return (field.touched || this.submitted()) && (field.invalid ||
      (key === 'efficiency' && this.source() === 'gateway' && field.value == null));
  }

  calculate(showErrors = true): void {
    if (showErrors) this.submitted.set(true);
    this.request?.unsubscribe();
    const { area, et0, kc, efficiency } = this.form.getRawValue();
    if (this.form.invalid || area === null || et0 === null || kc === null) {
      this.result.set({ kind: 'idle' });
      return;
    }
    if (this.source() === 'offline') {
      const value = estimate(area, et0, kc, efficiency);
      this.result.set(value ? { kind: 'ready', value } :
        { kind: 'error', message: 'These values are too large for the demonstration estimate.' });
      return;
    }
    if (efficiency === null) {
      this.result.set({ kind: 'error', message: 'Enter irrigation efficiency to request a live estimate. Gross demand is unavailable without it.' });
      return;
    }
    this.result.set({ kind: 'loading' });
    this.request = this.api.preview({ areaM2: area, et0, kc, efficiencyPercent: efficiency })
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: response => this.result.set({ kind: 'ready',
          value: { etc: response.etcMm, net: response.cropUseM3, gross: response.grossM3 } }),
        error: error => this.result.set({ kind: 'error', message: this.message(error) }),
      });
  }

  save(): void {
    if (this.days().length) this.store.savePlan(this.startValue(), this.lengthValue());
  }

  private message(error: unknown): string {
    if (error instanceof HttpErrorResponse && error.status === 400) {
      return 'MS4 rejected these inputs. Check the numeric values and try again.';
    }
    if (error instanceof TimeoutError || (error instanceof HttpErrorResponse && (error.status === 0 || error.status >= 500))) {
      return 'The Gateway or MS4 is unavailable. Try again when the service responds, or explicitly choose offline demonstration.';
    }
    return 'The Gateway did not return a usable MS4 response. No live estimate is available.';
  }
}
