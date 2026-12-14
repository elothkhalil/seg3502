import {Injectable, InjectionToken} from '@angular/core';
import * as L from 'leaflet';
import {Point} from './api';

export interface MapHandle {destroy():void}
export interface MapAdapter {draw(host:HTMLElement,paths:Point[][],point:Point|null,choose?:(p:Point)=>void):MapHandle}
export const MAP_ADAPTER=new InjectionToken<MapAdapter>('MAP_ADAPTER');
@Injectable()
export class LeafletMapAdapter implements MapAdapter {
  draw(host:HTMLElement,paths:Point[][],point:Point|null,choose?:(p:Point)=>void):MapHandle {
    const map=L.map(host,{scrollWheelZoom:false,zoomControl:true,attributionControl:true});
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{attribution:'© OpenStreetMap contributors',maxZoom:19}).addTo(map);
    const lines=paths.filter(p=>p.length>0).map(p=>L.polyline(p.map(v=>[v.latitude,v.longitude] as L.LatLngTuple),{color:'#275b45',weight:5}).addTo(map));
    let marker:L.CircleMarker|undefined;
    const show=(p:Point)=>{marker?.remove();marker=L.circleMarker([p.latitude,p.longitude],{radius:9,color:'#ffffff',weight:3,fillColor:'#aa5930',fillOpacity:1}).addTo(map);marker.bindTooltip('Point de rencontre');};
    if(point)show(point);
    if(lines.length){const group=L.featureGroup(lines);map.fitBounds(group.getBounds(),{padding:[22,22],maxZoom:15});}
    else map.setView(point?[point.latitude,point.longitude]:[45.42,-75.7],11);
    if(choose)map.on('click',(e:L.LeafletMouseEvent)=>{const p={latitude:Number(e.latlng.lat.toFixed(6)),longitude:Number(e.latlng.lng.toFixed(6))};show(p);choose(p);});
    const resize=new ResizeObserver(()=>map.invalidateSize());resize.observe(host);
    return {destroy(){resize.disconnect();map.remove();}};
  }
}
