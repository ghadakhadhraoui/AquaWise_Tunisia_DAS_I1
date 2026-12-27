import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';

import { finishLogin, signIn, token } from './app/core/login';

// The environment workspace owns its hash navigation and global theme.
finishLogin().then(async () => {
  const path = location.pathname.replace(/\/$/, '');
  if (['', '/ms2-home', '/ms2-environment'].includes(path)) {
    // The home page is public. Only the workspace needs an account.
    if (!token() && (path === '/ms2-environment' || location.hash === '#ms2-environment')) {
      await signIn('/ms2-environment' + (path ? location.hash : ''));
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
