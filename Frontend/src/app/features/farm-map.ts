import { AfterViewInit, Component, ElementRef, EventEmitter, Input, OnChanges, OnDestroy, Output, ViewChild, signal } from '@angular/core';
import * as L from 'leaflet';

interface Place { id: string; name: string; latitude: number|null; longitude: number|null }
type Point = {latitude:number; longitude:number};

@Component({
  selector:'aw-farm-map',
  template: `
    <div class="map-tools">
      <button type="button" class="btn" (click)="overview()">All farms</button>
      <button type="button" class="btn" (click)="center()">Use map centre</button>
      <button type="button" class="btn" (click)="locate()">Use my location</button>
    </div>
    <div #canvas class="farm-map" aria-label="Farm locations. Click to choose coordinates or pan with arrow keys and use map centre."></div>
    <p aria-live="polite">{{status()}}</p>
    @if (offline()) { <p role="alert">Map tiles unavailable. You can still enter coordinates below.</p> }
  `,
  styles:`
    .farm-map{height:clamp(280px,42vh,460px);border-radius:14px;border:2px solid #163749;isolation:isolate;z-index:0}
    .map-tools{display:flex;flex-wrap:wrap;gap:8px;margin:12px 0}
    p{margin:8px 0;font-size:.9rem}
  `
})
export class FarmMap implements AfterViewInit, OnChanges, OnDestroy {
  @Input() places:Place[]=[];
  @Input() selected='';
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
  status=signal('Blue dots mark saved farms. Click the map to set the orange point for a new farm.');
  offline=signal(false);

  ngAfterViewInit(){
    const el=this.canvas.nativeElement;
    const map=this.map=L.map(el,{scrollWheelZoom:false,maxZoom:19,minZoom:3}).setView([34.3,9.5],6);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{
      attribution:'&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',maxZoom:19
    }).on('tileerror',()=>this.offline.set(true)).on('tileload',()=>this.offline.set(false)).addTo(map);
    this.saved.addTo(map);
    map.on('click',e=>this.pick(e.latlng));
    this.observer=new ResizeObserver(()=>map.invalidateSize());
    this.observer.observe(el);
    this.render(true);
  }
  ngOnChanges(changes:import('@angular/core').SimpleChanges){
    this.render(!!changes['places'] || !!changes['selected']);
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
        const dot=L.circleMarker(ll,{color:'white',weight:3,fillOpacity:1,fillColor:'#076799',
          radius:farm.id===this.selected?10:7,bubblingMouseEvents:false}).addTo(this.saved).bindTooltip(label);
        dot.on('click',()=>{this.choose.emit(farm.id);map.setView(ll,14);});
        if(farm.id===this.selected){map.setView(ll,13);dot.openTooltip();}
      }
    }
    this.draft?.remove();
    if(this.latitude!=null && this.longitude!=null && Math.abs(this.latitude)<=90 && Math.abs(this.longitude)<=180){
      const ll=L.latLng(this.latitude,this.longitude);
      this.draft=L.circleMarker(ll,{color:'#fff',fillColor:'#d74d09',radius:9,fillOpacity:1,interactive:false}).addTo(map);
      if(!map.getBounds().contains(ll))map.panTo(ll);
    }else if(this.latitude==null && this.longitude==null){
      this.status.set('Blue dots mark saved farms. Click the map to choose a new location.');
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
