import { AfterViewInit, Component, ElementRef, EventEmitter, Input, OnChanges, OnDestroy, Output, ViewChild, signal } from '@angular/core';
import * as L from 'leaflet';

interface Place { id: string; name: string; latitude: number|null; longitude: number|null }
type Point = {latitude:number; longitude:number};

@Component({
  selector:'aw-farm-map',
  template: `
    <div #canvas class="farm-map" aria-label="Farm locations. Click to choose coordinates or pan with arrow keys and use map centre."></div>
    <div class="map-tools">
      <p aria-live="polite">{{status()}}</p>
      <button type="button" class="btn small" (click)="overview()">All farms</button>
      @if (picking) {
        <button type="button" class="btn small" (click)="center()">Use map centre</button>
        <button type="button" class="btn small" (click)="locate()">Use my location</button>
      }
    </div>
    @if (offline()) { <p class="notice warn" role="alert">The map cannot be loaded. You can still enter coordinates.</p> }
  `,
  styles:`
    :host{display:block;min-width:0}
    .farm-map{height:380px;border:1px solid var(--border);border-radius:var(--radius-s);isolation:isolate;z-index:0}
    .map-tools{display:flex;flex-wrap:wrap;align-items:center;gap:8px;margin-top:10px}
    p{flex:1;min-width:200px;font-size:13px}
  `
})
export class FarmMap implements AfterViewInit, OnChanges, OnDestroy {
  @Input() places:Place[]=[];
  @Input() selected='';
  /** True while a new farm is added: only then a click on the map chooses its coordinates. */
  @Input() picking=false;
  @Input() latitude:number|null=null;
  @Input() longitude:number|null=null;
  @Output() picked=new EventEmitter<Point>();
  @Output() choose=new EventEmitter<string>();
  @Output() showAll=new EventEmitter<void>();
  @ViewChild('canvas') canvas!:ElementRef<HTMLElement>;
  private map?:L.Map;
  private saved=L.layerGroup();
  private draft?:L.CircleMarker;
  private observer?:ResizeObserver;
  status=signal('Select a farm in the list or on the map.');
  offline=signal(false);

  ngAfterViewInit(){
    const el=this.canvas.nativeElement;
    const map=this.map=L.map(el,{scrollWheelZoom:false,maxZoom:19,minZoom:3}).setView([34.3,9.5],6);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{
      attribution:'&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',maxZoom:19
    }).on('tileerror',()=>this.offline.set(true)).on('tileload',()=>this.offline.set(false)).addTo(map);
    this.saved.addTo(map);
    map.on('click',e=>{if(this.picking)this.pick(e.latlng);});
    this.observer=new ResizeObserver(()=>map.invalidateSize());
    this.observer.observe(el);
    this.render(true);
  }
  ngOnChanges(changes:import('@angular/core').SimpleChanges){
    this.render(!!changes['places'] || !!changes['selected']);
    if(changes['picking'])this.status.set(this.picking?'Click the map to place the new farm.':'Select a farm in the list or on the map.');
  }
  private render(focus:boolean){
    if(!this.map)return;
    const map=this.map;
    if(focus){
      this.saved.clearLayers();
      for(const farm of this.places){
        if(farm.latitude==null || farm.longitude==null)continue;
        const ll=L.latLng(farm.latitude,farm.longitude);
        const label=document.createElement('strong');
        label.textContent=farm.name;
        const dot=L.circleMarker(ll,{color:'var(--surface)',weight:2,fillOpacity:1,fillColor:'var(--accent)',
          radius:farm.id===this.selected?10:7,bubblingMouseEvents:false}).addTo(this.saved).bindTooltip(label);
        dot.on('click',()=>{this.choose.emit(farm.id);map.setView(ll,14);});
        if(farm.id===this.selected){map.setView(ll,13);dot.openTooltip();}
      }
    }
    this.draft?.remove();
    if(this.picking && this.latitude!=null && this.longitude!=null && Math.abs(this.latitude)<=90 && Math.abs(this.longitude)<=180){
      const ll=L.latLng(this.latitude,this.longitude);
      this.draft=L.circleMarker(ll,{color:'var(--surface)',weight:2,fillColor:'var(--chart-b)',radius:9,fillOpacity:1,interactive:false}).addTo(map);
      if(!map.getBounds().contains(ll))map.panTo(ll);
    }
  }
  overview(){
    this.showAll.emit();
    const points:L.LatLngTuple[]=[];
    for(const p of this.places) if(p.latitude!=null&&p.longitude!=null)points.push([p.latitude,p.longitude]);
    if(points.length)this.map?.fitBounds(points,{padding:[32,32],maxZoom:14});
    else this.map?.setView([34.3,9.5],6);
  }
  private pick(point:L.LatLng){
    const {lat,lng}=point.wrap();
    this.picked.emit({latitude:+lat.toFixed(6),longitude:+lng.toFixed(6)});
    this.status.set('New location selected. Review the coordinates before saving.');
  }
  center(){if(this.map)this.pick(this.map.getCenter());}
  locate(){
    if(!navigator.geolocation){this.status.set('Location unavailable. Select a point manually.');return;}
    navigator.geolocation.getCurrentPosition(({coords})=>{
      if(!this.map)return;
      const point=L.latLng(coords.latitude,coords.longitude);
      this.map.setView(point,16); this.pick(point);
    },()=>this.status.set('Location unavailable. Click the map or enter coordinates.'),{timeout:10000});
  }
  ngOnDestroy(){this.observer?.disconnect();this.map?.remove();this.map=undefined;}
}
