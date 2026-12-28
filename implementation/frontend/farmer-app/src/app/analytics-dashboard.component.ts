import { CommonModule } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Component, Inject, OnInit } from '@angular/core';
import { catchError, forkJoin, map, Observable, of } from 'rxjs';
import Keycloak from 'keycloak-js';

type Result<T> = { value: T | null; available: boolean };
type Plot = { id: number; areaM2: number; irrigationSetup?: { type: string; efficiency: number } | null };
type Farm = { id: number; name: string; governorate: string; plots: Plot[] };
type AnalyticsData = {
  environment: Result<any>; crops: Result<any[]>; assessments: Result<any[]>; plantings: Result<any[]>;
  estimates: Result<any[]>; seasonal: Result<any[]>; sources: Result<any[]>; deliveries: Result<any[]>;
  storage: Result<any[]>; records: Result<any[]>; planDays: Result<any[]>; differences: Result<any[]>;
};

@Component({
  selector: 'aw-analytics-dashboard',
  standalone: true,
  imports: [CommonModule],
  template: `
    <section class="analytics" aria-labelledby="analytics-title">
      <div class="analytics-head">
        <div><p class="eyebrow">FARMER OVERVIEW</p><h2 id="analytics-title">Unified farm analytics</h2><p>Owner-scoped information gathered through the AquaWise API Gateway from MS1–MS6.</p></div>
        <button class="refresh" type="button" (click)="load()" [disabled]="loading">{{ loading ? 'Loading…' : '↻ Refresh overview' }}</button>
      </div>
      <div class="notice" *ngIf="!keycloak.authenticated">Sign in to see your private farm analytics.</div>
      <div class="notice loading" *ngIf="loading && keycloak.authenticated">Loading current information from the six services…</div>
      <div class="notice warn" *ngIf="loadError">Farm overview could not be loaded. Check the Gateway and sign-in session, then refresh.</div>

      <ng-container *ngIf="data && farms as farmRows">
        <div class="metric-grid">
          <article class="metric"><span>Farms</span><strong>{{ farmRows.length }}</strong><small>MS1 · {{ sourceLabel(farmsAvailable) }}</small></article>
          <article class="metric"><span>Plots</span><strong>{{ plotCount }}</strong><small>Across your farms</small></article>
          <article class="metric"><span>Area tracked</span><strong>{{ totalArea === null ? 'Unknown' : (totalArea | number:'1.0-2') + ' m²' }}</strong><small>Sum of returned plot areas</small></article>
          <article class="metric"><span>Irrigation setups</span><strong>{{ setupCount }}</strong><small>Efficiency shown in MS1</small></article>
        </div>

        <div class="grid two">
          <article class="card">
            <div class="card-head"><div><h3>Environment</h3><p>MS2 · {{ selectedPlot ? 'Plot '+selectedPlot.id : 'No plot selected' }}</p></div><span class="status" [class.warn]="!data.environment.available">{{ data.environment.available ? 'Available' : 'Unavailable' }}</span></div>
            <ng-container *ngIf="data.environment.value as environment">
              <div class="kv-grid"><div><small>Latest ET₀</small><strong>{{ latestWeather?.et0Mm == null ? 'Unknown' : latestWeather.et0Mm + ' mm' }}</strong></div><div><small>Rainfall summaries</small><strong>{{ rainfallLabel }}</strong></div><div><small>Soil observations</small><strong>{{ environment.soil?.length ?? 0 }}</strong></div><div><small>Weather freshness</small><strong>{{ latestWeather ? (latestWeather.stale ? 'Outdated' : 'Current') : 'Unknown' }}</strong></div></div>
              <p class="source" *ngIf="latestWeather">{{ latestWeather.forDate }} · {{ latestWeather.provider }}</p>
              <div class="list" *ngFor="let soil of (environment.soil ?? []).slice(0,2)"><strong>{{ soil.texture }} soil</strong><span>pH {{ soil.ph ?? 'Unknown' }} · {{ soil.source }}</span></div>
              <p class="empty" *ngIf="environment.dataMissing">No environment observations recorded for this plot.</p>
              <p class="source" *ngIf="environment.climate?.length">Rainfall totals use recorded monthly values only; missing amounts remain unknown.</p>
            </ng-container>
            <p class="empty" *ngIf="!selectedPlot">Add a plot to view environmental data.</p>
          </article>

          <article class="card">
            <div class="card-head"><div><h3>Crops & planting</h3><p>MS3 · sourced catalogue and owner-scoped records</p></div><span class="status" [class.warn]="!data.crops.available">{{ data.crops.available ? 'Available' : 'Unavailable' }}</span></div>
            <div class="kv-grid"><div><small>Crop profiles</small><strong>{{ data.crops.value?.length ?? 'Unknown' }}</strong></div><div><small>Plantings on this plot</small><strong>{{ data.plantings.value?.length ?? 'Unknown' }}</strong></div><div><small>Recorded Kc stages</small><strong>{{ kcStageCount }}</strong></div><div><small>Suitability checks</small><strong>{{ data.assessments.value?.length ?? 'Unknown' }}</strong></div></div>
            <div class="list" *ngFor="let crop of (data.crops.value ?? []).slice(0,4)"><strong>{{ crop.name }}</strong><span>{{ kcSummary(crop) }}</span></div>
            <div class="list" *ngFor="let planting of (data.plantings.value ?? []).slice(0,3)"><strong>Planted: {{ cropName(planting.cropId) }}</strong><span>{{ planting.plantedOn }} · stage is not stored on the approved planting model</span></div>
            <div class="list" *ngFor="let assessment of (data.assessments.value ?? []).slice(0,2)"><strong>Assessment: {{ assessment.status }}</strong><span>{{ assessment.reason }}</span></div>
            <p class="empty" *ngIf="data.assessments.available && data.assessments.value?.length === 0">No assessment records for this plot.</p>
            <p class="source">Suitability remains UNKNOWN unless a verified, sourced ruleset returns another status.</p>
          </article>

          <article class="card">
            <div class="card-head"><div><h3>Water demand</h3><p>MS4 · planning estimates in m³</p></div><span class="status" [class.warn]="!data.estimates.available">{{ data.estimates.available ? 'Available' : 'Unavailable' }}</span></div>
            <div class="demand-summary"><strong>{{ latestEstimate?.totalM3 == null ? 'Unknown' : (latestEstimate.totalM3 | number:'1.1-2') + ' m³' }}</strong><span>{{ latestEstimate ? (latestEstimate.from + ' – ' + latestEstimate.to) : 'No weekly estimate available' }}</span></div>
            <div class="bars" *ngIf="latestEstimate?.days?.length">
              <div class="bar-row" *ngFor="let day of latestEstimate.days"><span>{{ day.date | date:'EEE d' }}</span><div class="track"><i [style.width.%]="barWidth(day.grossM3, latestEstimate.days)"></i></div><b>{{ day.grossM3 | number:'1.0-1' }}</b></div>
            </div>
            <p class="empty" *ngIf="data.estimates.available && !latestEstimate">No weekly estimates yet.</p>
            <p class="source">Seasonal estimates: {{ data.seasonal.value?.length ?? 'Unknown' }}<ng-container *ngIf="latestSeasonal"> · latest {{ latestSeasonal.scenario }}: {{ latestSeasonal.totalM3 | number:'1.1-2' }} m³</ng-container> · Kc and ET₀ provenance appears in estimate details.</p>
          </article>

          <article class="card">
            <div class="card-head"><div><h3>Water budget</h3><p>MS5 · current estimate window</p></div><span class="status" [class.warn]="!budget?.available || budget.value?.status==='UNKNOWN'">{{ budget?.value?.status ?? 'Unknown' }}</span></div>
            <div class="kv-grid"><div><small>Declared sources</small><strong>{{ declaredSupplyLabel }}</strong></div><div><small>Expected deliveries</small><strong>{{ deliveryLabel }}</strong></div><div><small>Latest storage reading</small><strong>{{ storageLabel }}</strong></div><div><small>Demand / supply gap</small><strong>{{ budget?.value?.gapM3 == null ? 'Unknown' : (budget.value.gapM3 | number:'1.1-2') + ' m³' }}</strong></div></div>
            <p class="source" *ngIf="budget?.value?.demandExplanation">{{ budget.value.demandExplanation }}</p>
            <p class="empty" *ngIf="!selectedPlot">Choose a plot to compare supply and demand.</p>
          </article>

          <article class="card wide">
            <div class="card-head"><div><h3>Irrigation journal</h3><p>MS6 · planned and actual values remain separate</p></div><span class="status" [class.warn]="!data.records.available">{{ data.records.available ? 'Available' : 'Unavailable' }}</span></div>
            <div class="kv-grid four"><div><small>Planned in window</small><strong>{{ plannedLabel }}</strong></div><div><small>Actual in window</small><strong>{{ actualLabel }}</strong></div><div><small>Actual − planned</small><strong>{{ differenceLabel }}</strong></div><div><small>Records / comparisons</small><strong>{{ data.records.value?.length ?? 'Unknown' }} / {{ data.differences.value?.length ?? 'Unknown' }}</strong></div></div>
            <div class="table-wrap" *ngIf="data.records.value?.length"><table><thead><tr><th>Date</th><th>Plot</th><th>Actual</th><th>Planned</th><th>Difference status</th></tr></thead><tbody><tr *ngFor="let record of data.records.value"><td>{{ record.date }}</td><td>{{ record.plotId }}</td><td>{{ record.volumeM3 | number:'1.1-2' }} m³</td><td>{{ record.difference?.plannedM3 == null ? 'Unknown' : (record.difference.plannedM3 | number:'1.1-2') + ' m³' }}</td><td>{{ record.difference ? (record.difference.flagged ? 'Review' : 'Within threshold') : 'No matching plan' }}</td></tr></tbody></table></div>
            <p class="empty" *ngIf="data.records.available && !data.records.value?.length">No irrigation records for this plot.</p>
          </article>
        </div>
        <p class="footnote">Unavailable services are labelled. Unknown amounts are not converted to zero. Demonstration observations are not live agricultural data or recommendations.</p>
      </ng-container>
    </section>
  `,
  styles: [`
    :host{display:block}.analytics{display:flex;flex-direction:column;gap:15px}.analytics-head{display:flex;justify-content:space-between;align-items:center;gap:16px}.analytics-head h2{margin:0;color:#194b41;font:800 21px Manrope,sans-serif}.analytics-head p:not(.eyebrow){margin:5px 0 0;color:#7c9088;font-size:11px}.refresh{border:1px solid #d5e5dc;background:#fff;color:#216f5e;border-radius:8px;padding:10px 13px;font-size:11px;font-weight:700;white-space:nowrap}.refresh:disabled{opacity:.55}.notice{border-radius:8px;background:#eef5f0;padding:12px;color:#53746a;font-size:11px}.notice.loading{background:#e9f2f7}.notice.warn{background:#fff1df;color:#856128}.metric-grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px}.metric,.card{border:1px solid #e2ece5;background:#fff;border-radius:12px;padding:16px;min-width:0}.metric{display:flex;flex-direction:column;gap:6px}.metric span,.metric small{font-size:10px;color:#799087}.metric strong{font:800 22px Manrope,sans-serif;color:#1a6555}.grid{display:grid;gap:12px}.grid.two{grid-template-columns:repeat(2,minmax(0,1fr))}.card-head{display:flex;align-items:flex-start;justify-content:space-between;gap:10px;margin-bottom:15px}.card h3{margin:0;color:#204c42;font:700 15px Manrope,sans-serif}.card-head p{margin:4px 0 0;color:#86978f;font-size:10px}.status{border-radius:20px;padding:5px 8px;background:#e8f3ec;color:#34745f;font-size:9px;font-weight:700;white-space:nowrap}.status.warn{background:#fff1db;color:#946a2e}.kv-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}.kv-grid.four{grid-template-columns:repeat(4,minmax(0,1fr))}.kv-grid small{display:block;color:#899a93;font-size:9px}.kv-grid strong{display:block;color:#2a594d;font-size:12px;margin-top:5px;overflow-wrap:anywhere}.source,.footnote{color:#80928a;font-size:9px;line-height:1.5}.source{margin:12px 0 0}.empty{padding:12px 0;color:#8b9b95;font-size:10px}.list{display:flex;justify-content:space-between;gap:10px;padding:8px 0;border-top:1px solid #edf2ef;color:#406357;font-size:10px}.list span{color:#80928a}.demand-summary{display:flex;align-items:baseline;gap:10px;flex-wrap:wrap}.demand-summary strong{font:800 24px Manrope,sans-serif;color:#146b59}.demand-summary span{color:#81928b;font-size:10px}.bars{display:grid;gap:7px;margin-top:14px}.bar-row{display:grid;grid-template-columns:52px 1fr 38px;align-items:center;gap:8px;color:#81938b;font-size:9px}.bar-row b{text-align:right;color:#476e61;font-size:10px}.track{height:8px;border-radius:20px;background:#edf3ef;overflow:hidden}.track i{display:block;height:100%;min-width:2px;border-radius:20px;background:linear-gradient(90deg,#70b99a,#168273)}.wide{grid-column:1/-1}.table-wrap{overflow:auto;margin-top:12px}table{width:100%;border-collapse:collapse;white-space:nowrap}th,td{text-align:left;padding:9px 8px;border-bottom:1px solid #edf2ef;font-size:10px;color:#547267}th{font-size:9px;color:#84978f;text-transform:uppercase;letter-spacing:.4px}.footnote{margin:0}@media(max-width:850px){.metric-grid{grid-template-columns:repeat(2,minmax(0,1fr))}.kv-grid.four{grid-template-columns:repeat(2,minmax(0,1fr))}}@media(max-width:620px){.analytics-head{align-items:flex-start;flex-direction:column}.grid.two{grid-template-columns:1fr}.wide{grid-column:auto}.metric-grid{gap:8px}.metric{padding:12px}.metric strong{font-size:19px}.kv-grid.four{grid-template-columns:repeat(2,minmax(0,1fr))}}
  `]
})
export class AnalyticsDashboardComponent implements OnInit {
  readonly base = '/api/v1';
  farms: Farm[] | null = null;
  farmsAvailable = false;
  data: AnalyticsData | null = null;
  budget: Result<any> | null = null;
  selectedPlot: Plot | null = null;
  rangeFrom = '';
  rangeTo = '';
  loading = false;
  loadError = false;

  constructor(private http: HttpClient, @Inject('AQUAWISE_KEYCLOAK') readonly keycloak: Keycloak) {}
  ngOnInit(): void { this.load(); }

  private safe<T>(request: Observable<T>): Observable<Result<T>> {
    return request.pipe(map(value => ({value, available: true})), catchError(() => of({value: null, available: false})));
  }

  load(): void {
    if (!this.keycloak.authenticated) return;
    this.loading = true; this.loadError = false;
    this.safe(this.http.get<Farm[]>(`${this.base}/farms`)).subscribe(result => {
      this.farmsAvailable = result.available;
      this.farms = result.value;
      if (!result.available || !result.value) { this.loadError = true; this.loading = false; return; }
      this.selectedPlot = result.value.flatMap(farm => farm.plots ?? [])[0] ?? null;
      if (!this.selectedPlot) { this.data = null; this.budget = null; this.loading = false; return; }
      this.loadPlotAnalytics(this.selectedPlot);
    });
  }

  private loadPlotAnalytics(plot: Plot): void {
    const now = new Date();
    const from = new Date(now); from.setDate(from.getDate() - 6);
    const fmt = (d: Date) => `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;
    this.rangeFrom = fmt(from); this.rangeTo = fmt(now);
    const params = (values: Record<string,string>) => new HttpParams({fromObject: values});
    const estimateParams = params({plotId: String(plot.id)});
    const budgetParams = params({plotId:String(plot.id),scenario:'Dashboard overview',from:this.rangeFrom,to:this.rangeTo});
    forkJoin({
      environment:this.safe(this.http.get<any>(`${this.base}/environment/plots/${plot.id}`)),
      crops:this.safe(this.http.get<any[]>(`${this.base}/crops`)),
      assessments:this.safe(this.http.get<any[]>(`${this.base}/crop-assessments/plots/${plot.id}`)),
      plantings:this.safe(this.http.get<any[]>(`${this.base}/plantings/plots/${plot.id}`)),
      estimates:this.safe(this.http.get<any[]>(`${this.base}/water-estimates/week`,{params:estimateParams})),
      seasonal:this.safe(this.http.get<any[]>(`${this.base}/water-estimates/seasonal`,{params:estimateParams})),
      sources:this.safe(this.http.get<any[]>(`${this.base}/water-sources`)),
      deliveries:this.safe(this.http.get<any[]>(`${this.base}/water-deliveries`)),
      storage:this.safe(this.http.get<any[]>(`${this.base}/storage-readings`)),
      records:this.safe(this.http.get<any[]>(`${this.base}/irrigation-records`,{params:estimateParams})),
      planDays:this.safe(of<any[]>([])),
      differences:this.safe(this.http.get<any[]>(`${this.base}/differences`,{params:estimateParams}))
    }).subscribe(data => {
      const latest = data.estimates.value?.[0];
      if (latest) { this.rangeFrom=latest.from; this.rangeTo=latest.to; }
      const planParams = new HttpParams({fromObject:{plotId:String(plot.id),from:this.rangeFrom,to:this.rangeTo}});
      this.safe(this.http.get<any[]>(`${this.base}/plan-days`,{params:planParams})).subscribe(planDays => {
      this.data = {...data, planDays};
      if (!latest) { this.budget = null; this.loading = false; return; }
      const exactRange = params({plotId:String(plot.id),scenario:'Dashboard overview',from:latest.from,to:latest.to});
      this.safe(this.http.get<any>(`${this.base}/seasonal-water-budget`,{params:exactRange})).subscribe(result => { this.budget=result; this.loading=false; });
      });
    });
  }

  get allPlots(): Plot[] { return (this.farms ?? []).flatMap(farm => farm.plots ?? []); }
  get plotCount(): number { return this.allPlots.length; }
  get totalArea(): number | null { const areas=this.allPlots.map(plot=>Number(plot.areaM2)).filter(Number.isFinite); return areas.length ? areas.reduce((sum,area)=>sum+area,0) : null; }
  get setupCount(): number { return this.allPlots.filter(plot=>plot.irrigationSetup).length; }
  get latestWeather(): any { return this.data?.environment.value?.weather?.[0] ?? null; }
  get rainfallLabel(): string { const rows=this.data?.environment.value?.climate ?? []; const known=rows.filter((r:any)=>r.rainMm!=null); return known.length ? `${known.reduce((sum:number,row:any)=>sum+Number(row.rainMm),0).toFixed(1)} mm recorded` : 'Unknown'; }
  get kcStageCount(): number | string { return this.data?.crops.value ? this.data.crops.value.reduce((sum:number,crop:any)=>sum+(crop.kcStages?.length ?? 0),0) : 'Unknown'; }
  get latestEstimate(): any { return this.data?.estimates.value?.[0] ?? null; }
  get latestSeasonal(): any { return this.data?.seasonal.value?.[0] ?? null; }
  get declaredSupplyLabel(): string { const rows=this.data?.sources.value; if(!rows) return 'Unknown'; if(!rows.length) return 'No sources'; const known=rows.filter((r:any)=>r.declaredM3!=null); const total=known.reduce((sum:number,r:any)=>sum+Number(r.declaredM3),0); return known.length===rows.length ? `${total.toFixed(1)} m³ declared` : known.length ? `At least ${total.toFixed(1)} m³; some unknown` : 'Unknown'; }
  get deliveryLabel(): string { const rows=this.data?.deliveries.value; if(!rows) return 'Unknown'; const pending=rows.filter((row:any)=>row.expectedOn>=this.rangeFrom && row.expectedOn<=this.rangeTo); const known=pending.filter((row:any)=>row.volumeM3!=null); if(!pending.length)return 'None recorded'; const total=known.reduce((sum:number,row:any)=>sum+Number(row.volumeM3),0); return known.length===pending.length ? `${total.toFixed(1)} m³ expected` : 'Some amounts unknown'; }
  get storageLabel(): string { const rows=this.data?.storage.value; if(!rows) return 'Unknown'; if(!rows.length)return 'No readings'; const latest=[...rows].sort((a:any,b:any)=>String(b.asOf).localeCompare(String(a.asOf)))[0]; return latest.volumeM3==null ? 'Unknown' : `${Number(latest.volumeM3).toFixed(1)} m³ · ${latest.asOf}`; }
  get plannedValue(): number | null { const rows=this.data?.planDays.value ?? []; if(!rows.length)return null; return rows.filter((row:any)=>row.date>=this.rangeFrom && row.date<=this.rangeTo).reduce((sum:number,row:any)=>sum+Number(row.plannedM3),0); }
  get actualValue(): number | null { const rows=this.data?.records.value ?? []; if(!rows.length)return null; return rows.filter((row:any)=>row.date>=this.rangeFrom && row.date<=this.rangeTo).reduce((sum:number,row:any)=>sum+Number(row.volumeM3),0); }
  get plannedLabel(): string { return this.plannedValue==null ? 'Unknown / no plan' : `${this.plannedValue.toFixed(1)} m³`; }
  get actualLabel(): string { return this.actualValue==null ? 'Unknown / no records' : `${this.actualValue.toFixed(1)} m³`; }
  get differenceLabel(): string { return this.plannedValue==null || this.actualValue==null ? 'Unknown' : `${(this.actualValue-this.plannedValue).toFixed(1)} m³`; }
  sourceLabel(available: boolean): string { return available ? 'connected' : 'unavailable'; }
  cropName(id: number): string { return this.data?.crops.value?.find((crop:any)=>crop.id===id)?.name ?? `Crop ${id}`; }
  kcSummary(crop: any): string { const stages=crop.kcStages ?? []; return stages.length ? stages.map((stage:any)=>`${stage.stage} · Kc ${stage.kc}`).join(', ') : 'No Kc stages recorded'; }
  barWidth(value: number, days: any[]): number { const max=Math.max(0,...days.map(day=>Number(day.grossM3)||0)); return max>0 ? Math.max(3,Number(value)/max*100) : 0; }
}
