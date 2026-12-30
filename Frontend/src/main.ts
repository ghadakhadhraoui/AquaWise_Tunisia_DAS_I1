import { bootstrapApplication } from '@angular/platform-browser';
import { App } from './app/app';
import { appConfig } from './app/app.config';
import { finishLogin } from './app/core/login';

// Keycloak returns to the page with a code in the address: it is exchanged before the router reads the address.
finishLogin()
  .then(() => bootstrapApplication(App, appConfig))
  .catch((error) => console.error(error));
