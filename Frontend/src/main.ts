import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';

import { finishLogin, token } from './app/core/login';

// The environment workspace owns its hash navigation and global theme.
finishLogin().then(async () => {
  if (['/ms2-home', '/ms2-environment'].includes(location.pathname.replace(/\/$/, ''))) {
    if (!token()) {
      location.replace('/live');
      return;
    }
    const { App: EnvironmentApp } = await import('./app/ms2/app');
    const theme = document.createElement('link');
    theme.rel = 'stylesheet';
    theme.href = '/ms2/styles.css';
    document.head.appendChild(theme);
    await bootstrapApplication(EnvironmentApp);
    return;
  }
  await bootstrapApplication(App, appConfig);
})
  .catch((err) => console.error(err));
