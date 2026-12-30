import { Component, inject, input } from '@angular/core';
import { Router } from '@angular/router';
import { signIn } from '../core/login';

/** Shown instead of a page that needs an account. After Keycloak, the farmer comes back to the same page. */
@Component({
  selector: 'aw-sign-in',
  template: `
    <section class="panel empty">
      <h3>Sign in to continue</h3>
      <p>{{ reason() }}</p>
      <button type="button" class="btn primary" (click)="login()">Sign in with Keycloak</button>
    </section>
  `,
})
export class SignIn {
  readonly reason = input('This page shows your own farms and plots.');
  private readonly router = inject(Router);

  login(): void {
    void signIn(this.router.url);
  }
}
