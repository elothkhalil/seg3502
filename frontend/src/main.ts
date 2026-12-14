import {bootstrapApplication} from '@angular/platform-browser';
import {provideHttpClient} from '@angular/common/http';
import {provideZonelessChangeDetection} from '@angular/core';
import {App} from './app';
import {MAP_ADAPTER,LeafletMapAdapter} from './map-adapter';
bootstrapApplication(App,{providers:[provideHttpClient(),provideZonelessChangeDetection(),{provide:MAP_ADAPTER,useClass:LeafletMapAdapter}]}).catch(console.error);
