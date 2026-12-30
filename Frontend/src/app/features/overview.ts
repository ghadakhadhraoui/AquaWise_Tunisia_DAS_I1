import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { loadPlots, Plot, problem, selectPlot } from '../core/farm-api';
import { Heading, Card } from '../shared/presentation';
import { account, signIn } from '../core/login';

@Component({imports:[Heading,Card],templateUrl:'./overview.html'})
export class Overview {
  plots=signal<Plot[]|null>(null); error=signal(''); account=account; login=signIn; select=selectPlot;
  constructor(){ if(account()) loadPlots(inject(HttpClient)).then(rows=>this.plots.set(rows)).catch(e=>this.error.set(problem(e))); }
}
