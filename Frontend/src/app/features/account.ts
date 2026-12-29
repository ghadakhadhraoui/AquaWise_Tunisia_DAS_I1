import { Component } from '@angular/core';
import { account, signIn, signOut } from '../core/login';
import { Card } from '../shared/presentation';

@Component({imports:[Card],template: `<aw-card title="Account">
  @if(account()){<p>Signed in as {{ account() }} · Africa/Tunis · m² and m³</p>
    <button class="btn" (click)="logout()">Sign out</button>}
  @else {<button class="btn primary" (click)="login()">Sign in with Keycloak</button>}
</aw-card>`})
export class Settings { account=account; login=signIn; logout=signOut; }
@Component({template:'<a href="/ms2-environment#notifications">Open notifications</a>'})
export class Notifications { constructor(){ location.replace('/ms2-environment#notifications'); } }
@Component({template:'<a href="/overview">Overview</a>'})
export class Welcome { constructor(){ location.replace('/overview'); } }
