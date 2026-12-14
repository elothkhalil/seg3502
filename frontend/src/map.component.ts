import {Component,ElementRef,EventEmitter,Input,OnChanges,OnDestroy,AfterViewInit,Output,ViewChild,inject} from '@angular/core';
import {Point} from './api';
import {MAP_ADAPTER,MapHandle} from './map-adapter';
@Component({selector:'trail-map',standalone:true,template:'<div #host class="map-host" role="img" aria-label="Tracé du sentier et point de rencontre"></div><div class="map-key"><span class="route-key"></span> Tracé CCN <span class="point-key"></span> Rencontre @if(selectable){<span>· Cliquez pour choisir le rendez-vous</span>}</div>'})
export class TrailMap implements AfterViewInit,OnChanges,OnDestroy {
 @Input() paths:Point[][]=[];@Input() point:Point|null=null;@Input() selectable=false;@Output() pointChange=new EventEmitter<Point>();
 @ViewChild('host') host!:ElementRef<HTMLElement>;private adapter=inject(MAP_ADAPTER);private handle?:MapHandle;private ready=false;
 ngAfterViewInit(){this.ready=true;this.render();}ngOnChanges(){if(this.ready)this.render();}ngOnDestroy(){this.handle?.destroy();}
 private render(){this.handle?.destroy();this.handle=this.adapter.draw(this.host.nativeElement,this.paths,this.point,this.selectable?p=>this.pointChange.emit(p):undefined);}
}
