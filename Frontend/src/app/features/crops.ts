import { Component, computed, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { toSignal } from '@angular/core/rxjs-interop';
import { DemoActions } from '../core/demo-actions';
import { CROPS, CROP_NAMES, CropName, estimate, volume } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { Icon } from '../shared/icon';
import { Heading, WorkspaceEmpty } from '../shared/presentation';

@Component({ imports: [ReactiveFormsModule, Icon, Heading, WorkspaceEmpty], templateUrl: './crops.html' })
export class CropsPage {
  readonly store = inject(DemoStore);
  readonly actions = inject(DemoActions);
  readonly query = new FormControl('', {nonNullable: true});
  readonly type = new FormControl('All crops', {nonNullable: true});
  private readonly search = toSignal(this.query.valueChanges, {initialValue: ''});
  private readonly cropType = toSignal(this.type.valueChanges, {initialValue: 'All crops'});
  readonly crops = CROPS;
  readonly matched = computed(() => CROP_NAMES.filter(name =>
    name.toLowerCase().includes(this.search().trim().toLowerCase()) && (this.cropType() === 'All crops' || CROPS[name].type === this.cropType())));
  readonly comparison = signal<CropName[]>([]);

  compare(name: CropName, checked: boolean): void {
    this.comparison.update(items => checked ? [...items, name] : items.filter(item => item !== name));
  }

  water(name: CropName): string {
    const plot = this.store.plot();
    return volume(plot ? estimate(plot.area, 6, CROPS[name].kc, plot.efficiency)?.gross : null);
  }
}
