import { FarmMap } from './farm-map';
import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Plot, IrrigationMethod, problem, selectPlot } from '../core/farm-api';
import { Heading, Card } from '../shared/presentation';
import { account, signIn } from '../core/login';

interface Farm {id:string; name:string; areaM2:number; latitude:number; longitude:number}
@Component({imports:[FarmMap,Heading,Card,FormsModule],templateUrl:'./farm.html',
styles:':host{display:grid;gap:18px} form,article{display:flex;flex-wrap:wrap;gap:14px;align-items:end;margin:18px 0} label{flex:1;min-width:145px}article{align-items:center;border-top:1px solid #b9d3de;padding-top:12px}article strong{flex:1}'})
export class FarmPage {
  account=account; login=signIn; select=selectPlot;
  api='/api/ms1/api/v1'; http=inject(HttpClient);
  farms=signal<Farm[]>([]); plots=signal<Plot[]>([]);
  busy=signal(false); error=signal(''); id='';
  farm={name:'',areaM2:null,latitude:null as number|null,longitude:null as number|null};
  plot={name:'',areaM2:null,efficiency:null as number|null,
    method:null as IrrigationMethod|null,flow:null as number|null};

  editingId=signal('');
  setup={method:null as IrrigationMethod|null,
    efficiency:null as number|null,flow:null as number|null};

  editIrrigation(p:Plot){
    this.setup={
      method:p.irrigationMethod ?? null,
      efficiency:p.efficiencyFraction==null
        ? null : Number((p.efficiencyFraction*100).toFixed(4)),
      flow:p.flowLps ?? null
    };
    this.editingId.set(p.id);
  }

  saveIrrigation(){
    void this.run(async()=>{
      await firstValueFrom(this.http.put(
        this.api+'/plots/'+this.editingId()+'/irrigation-setup',
        {
          irrigationMethod:this.setup.method,
          efficiencyFraction:this.setup.efficiency==null
            ? null : Number((this.setup.efficiency/100).toFixed(6)),
          flowLps:this.setup.flow
        }
      ));
      this.editingId.set('');
      await this.open(this.id);
    });
  }
  constructor(){if(account())void this.run(()=>this.load());}
  async run(work:()=>Promise<void>){
    if(this.busy()) return;
    this.busy.set(true);this.error.set('');
    try{await work();}catch(e){this.error.set(problem(e));}finally{this.busy.set(false);}
  }
  async load(){
    const rows=await firstValueFrom(this.http.get<Farm[]>(this.api+'/farms'));
    this.farms.set(rows);this.id ||= rows[0]?.id ?? '';
    if(this.id)await this.open(this.id);
  }
  async open(id:string){
    this.id=id;this.plots.set([]);this.editingId.set('');
    this.plots.set(await firstValueFrom(this.http.get<Plot[]>(this.api+'/farms/'+id+'/plots')));
  }
  setLocation(point:{latitude:number;longitude:number}){Object.assign(this.farm,point);}
  showFarmDirectory(){
    document.getElementById('farm-directory')
      ?.scrollIntoView({behavior:'smooth',block:'start'});
  }
  choose(id:string){void this.run(()=>this.open(id));}
  addFarm(){void this.run(async()=>{
    const row=await firstValueFrom(this.http.post<Farm>(this.api+'/farms',this.farm));
    this.id=row.id;this.farm={name:'',areaM2:null,latitude:null,longitude:null};await this.load();
  });}
  addPlot(){void this.run(async()=>{
    const {name,areaM2,efficiency,method,flow}=this.plot;
    const row=await firstValueFrom(this.http.post<Plot>(this.api+'/farms/'+this.id+'/plots',
      {name,areaM2,irrigationMethod:method,flowLps:flow,
      efficiencyFraction:efficiency==null?null:Number((efficiency/100).toFixed(6))}));
    selectPlot(row.id);this.plot={name:'',areaM2:null,efficiency:null,method:null,flow:null};await this.open(this.id);
  });}
  archive(p:Plot){void this.run(async()=>{
    await firstValueFrom(this.http.patch(this.api+'/plots/'+p.id+'/archived',{archived:!p.archived}));
    await this.open(this.id);
  });}
}
