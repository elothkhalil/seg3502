import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpHeaders, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

@Injectable({providedIn:'root'})
export class Api {
  private http=inject(HttpClient); private csrf='';
  async token(){const r=await this.get<any>('/session/csrf');this.csrf=r.token;}
  async get<T>(path:string):Promise<T>{try{return await firstValueFrom(this.http.get<T>('/api'+path));}catch(e){throw this.failure(e);}}
  async post<T=any>(path:string,body:any):Promise<T>{if(!this.csrf)await this.token();try{return await firstValueFrom(this.http.post<T>('/api'+path,body,{headers:{'X-CSRF-TOKEN':this.csrf}}));}catch(e){throw this.failure(e);}}
  async login(email:string,password:string){await this.token();try{await firstValueFrom(this.http.post('/api/auth/login',new HttpParams().set('username',email).set('password',password),{headers:{'X-CSRF-TOKEN':this.csrf,'Content-Type':'application/x-www-form-urlencoded'}}));}catch(e){throw this.failure(e);}await this.token();}
  async logout(){await this.post('/auth/logout',{});this.csrf='';await this.token();}
  private failure(e:unknown){return new Error(e instanceof HttpErrorResponse ? (e.error?.code || (e.status===0?'NETWORK_UNAVAILABLE':'HTTP_'+e.status)) : 'REQUEST_FAILED');}
}
export interface Point {latitude:number;longitude:number}
export interface Hike {id:string;title:string;description:string;trailCcnId:string;trailName:string;difficulty:string;meetingPoint:string;startsAt:string;registrationDeadline:string;capacity:number;remainingPlaces:number;organizerDisplayName:string;full:boolean;levelCompatible:boolean|null;membershipAllowsSignUp:boolean|null;trailDataAsOf:string;meetingCoordinates:Point|null;geometry:Point[][]}
