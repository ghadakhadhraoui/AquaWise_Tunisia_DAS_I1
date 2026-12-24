import { Component, ElementRef, afterNextRender, computed, inject, input, viewChild } from '@angular/core';
import { FormControl, FormRecord, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { DemoActions, DialogField, DialogSpec } from '../core/demo-actions';
import { SAMPLE_DAY } from '../core/demo-model';
import { Icon } from './icon';

@Component({ selector: 'aw-demo-dialog', imports: [ReactiveFormsModule, Icon], templateUrl: './demo-dialog.html' })
export class DemoDialog {
  readonly spec = input.required<DialogSpec>();
  private readonly actions = inject(DemoActions);
  private readonly element = viewChild.required<ElementRef<HTMLDialogElement>>('modal');
  readonly maxDate = SAMPLE_DAY;
  readonly form = computed(() => new FormRecord<FormControl<string | number | null>>(
    Object.fromEntries(this.spec().fields.map(field => [
      field.name, new FormControl(field.value ?? (field.type === 'number' ? null : ''), this.validators(field)),
    ])),
  ));

  constructor() { afterNextRender(() => this.element().nativeElement.showModal()); }

  close(): void {
    this.element().nativeElement.close();
    this.actions.dismiss();
  }

  cancel(event: Event): void {
    event.preventDefault();
    this.close();
  }

  save(): void {
    this.form().markAllAsTouched();
    if (this.form().invalid) return;
    const spec = this.spec();
    const values = this.form().getRawValue();
    this.close();
    spec.save(values);
  }

  error(name: string): boolean {
    const control = this.form().controls[name];
    return control.touched && control.invalid;
  }

  private validators(field: DialogField): ValidatorFn[] {
    const result: ValidatorFn[] = field.optional ? [] : [Validators.required];
    if (field.type === 'number') {
      result.push(control => control.value == null || Number.isFinite(control.value) ? null : { invalidNumber: true });
      if (field.min !== undefined) result.push(Validators.min(field.min));
      if (field.max !== undefined) result.push(Validators.max(field.max));
    } else if (field.type === 'date') {
      result.push(control => control.value && control.value <= SAMPLE_DAY && Number.isFinite(Date.parse(control.value))
        ? null : { invalidDate: true });
    } else if (field.type === 'select') {
      result.push(control => field.options?.some(item => item.value === control.value) ? null : { invalidOption: true });
    } else {
      result.push(Validators.pattern(/\S/));
    }
    return result;
  }
}
