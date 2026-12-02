import { Component, computed, inject } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { DemoActions } from '../core/demo-actions';
import { AreaUnit, SAMPLE_DAY } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { Card, Heading } from '../shared/presentation';

@Component({ imports: [RouterLink, Card, Heading], templateUrl: './welcome.html' })
export class Welcome {
  readonly store = inject(DemoStore);
  readonly actions = inject(DemoActions);
}

@Component({ imports: [RouterLink, ReactiveFormsModule, Card, Heading], templateUrl: './settings.html' })
export class Settings {
  readonly store = inject(DemoStore);
  readonly actions = inject(DemoActions);
  private readonly initial = this.store.state();
  readonly form = new FormGroup({
    name: new FormControl(this.initial.name, { nonNullable: true, validators: [Validators.required, Validators.maxLength(100)] }),
    defaultFarmId: new FormControl(this.initial.defaultFarmId, { nonNullable: true }),
    unit: new FormControl<AreaUnit>(this.initial.unit, { nonNullable: true }),
    alerts: new FormControl(this.initial.alerts, { nonNullable: true }),
  });

  save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const values = this.form.getRawValue();
    this.store.preferences({ ...values, name: values.name.trim() || 'Farmer' });
    this.store.notify('Preferences saved locally');
  }
}

@Component({ imports: [RouterLink, Card, Heading], templateUrl: './notifications.html' })
export class Notifications {
  readonly store = inject(DemoStore);
  readonly actions = inject(DemoActions);
  readonly reminder = computed(() => this.store.state().alerts && !!this.store.plot() &&
    !this.store.logs().some(item => item.day === SAMPLE_DAY));
}
