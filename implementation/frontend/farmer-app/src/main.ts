import { provideHttpClient, withInterceptors, HttpInterceptorFn } from '@angular/common/http';
import { bootstrapApplication } from '@angular/platform-browser';
import { from, switchMap } from 'rxjs';
import Keycloak from 'keycloak-js';
import { AppComponent } from './app/app.component';
import './styles.css';

const keycloak = new Keycloak({
  url: 'http://localhost:18180',
  realm: 'aquawise',
  clientId: 'aquawise-angular'
});

const bearerInterceptor: HttpInterceptorFn = (request, next) => {
  // Access tokens are short-lived. Refresh before protected API calls so a still-active
  // Keycloak SSO session does not leave the SPA sending an expired JWT indefinitely.
  return from(keycloak.updateToken(30)).pipe(
    switchMap(() => {
      const token = keycloak.token;
      return next(token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request);
    })
  );
};

async function start(): Promise<void> {
  try {
    await keycloak.init({ onLoad: 'check-sso', pkceMethod: 'S256', checkLoginIframe: false });
  } catch (error) {
    console.error('Keycloak could not be reached. Sign-in will be available after the identity service starts.', error);
  }
  await bootstrapApplication(AppComponent, { providers: [provideHttpClient(withInterceptors([bearerInterceptor])), { provide: 'AQUAWISE_KEYCLOAK', useValue: keycloak }] });
}

void start();
