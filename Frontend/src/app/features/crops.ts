import { Component, computed, inject, signal, OnInit } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { DecimalPipe } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { DemoActions } from '../core/demo-actions';
import { CROPS, CROP_NAMES, CropName, estimate, volume } from '../core/demo-model';
import { DemoStore } from '../core/demo-store';
import { Ms3CropService, CropProfile } from '../core/ms3-crop.service';
import { Icon } from '../shared/icon';
import { Heading, WorkspaceEmpty } from '../shared/presentation';

interface CropViewModel {
  id: string | number;
  name: string;
  kc: number | null;
  stage: string;
  type?: string;
  fit?: string;
  why?: string;
}

@Component({
  imports: [ReactiveFormsModule, DecimalPipe, Icon, Heading, WorkspaceEmpty],
  templateUrl: './crops.html'
})
export class CropsPage implements OnInit {
  readonly store = inject(DemoStore);
  readonly actions = inject(DemoActions);
  readonly cropService = inject(Ms3CropService);

  readonly query = new FormControl('', { nonNullable: true });
  readonly type = new FormControl('All crops', { nonNullable: true });

  private readonly search = toSignal(this.query.valueChanges, { initialValue: '' });
  private readonly cropType = toSignal(this.type.valueChanges, { initialValue: 'All crops' });

  // Real crops from MS3 or demo fallback
  readonly crops = signal<CropViewModel[]>([]);
  readonly isLoading = signal(false);
  readonly error = signal<string | null>(null);

  // Keep original CROPS for backward compatibility
  readonly democrops = CROPS;

  readonly matched = computed(() => {
    const allcrops = this.crops();
    return allcrops.filter(crop =>
      crop.name.toLowerCase().includes(this.search().trim().toLowerCase()) &&
      (this.cropType() === 'All crops' || crop.type === this.cropType())
    );
  });

  readonly comparison = signal<string[]>([]);

  lookup(name: string) { return this.crops().find(c => c.name === name); }

  demoName(name: string) { return CROP_NAMES.find(item => item === name); }

  ngOnInit() {
    this.loadCrops();
  }

  private loadCrops(): void {
    this.isLoading.set(true);
    this.error.set(null);

    // Try to load from MS3 API
    this.cropService.getCropCatalogue().subscribe({
      next: (crops) => {
        this.crops.set(this.convertToViewModels(crops));
        this.isLoading.set(false);
      },
      error: (err) => {
        console.warn('MS3 service unavailable, using demo data:', err);
        // Fall back to demo data
        this.crops.set(this.convertDemoToViewModels());
        this.error.set('Using sample crop data (backend service unavailable)');
        this.isLoading.set(false);
      }
    });
  }

  private convertToViewModels(crops: CropProfile[]): CropViewModel[] {
    return crops.map(crop => ({
      id: crop.id,
      name: crop.name,
      kc: crop.kcStages.length > 0 ? crop.kcStages[0].kc : null,
      stage: crop.kcStages.length > 0 ? crop.kcStages[0].stage : 'Unknown',
      type: this.guessCropType(crop.name),
      fit: 'Review needed',
      why: crop.localNote || crop.description || 'No description available'
    }));
  }

  private convertDemoToViewModels(): CropViewModel[] {
    return CROP_NAMES.map(name => ({
      id: name,
      name,
      kc: CROPS[name].kc,
      stage: CROPS[name].stage,
      type: CROPS[name].type,
      fit: CROPS[name].fit,
      why: CROPS[name].why
    }));
  }

  private guessCropType(cropName: string): string {
    const name = cropName.toLowerCase();
    if (['citrus', 'apple', 'olive', 'mango', 'banana'].some(t => name.includes(t))) return 'Tree';
    if (['alfalfa', 'clover'].some(t => name.includes(t))) return 'Forage';
    if (['cotton', 'rice', 'wheat', 'corn', 'barley'].some(t => name.includes(t))) return 'Field';
    return 'Vegetable';
  }

  compare(name: string, checked: boolean): void {
    this.comparison.update(items => checked ? [...items, name] : items.filter(item => item !== name));
  }

  water(name: string): string {
    const plot = this.store.plot();
    const crop = this.crops().find(c => c.name === name);
    if (!crop || crop.kc == null || !plot) return 'N/A';
    return volume(estimate(plot.area, 6, crop.kc, plot.efficiency)?.gross ?? null);
  }
}
