import { signal } from '@angular/core';
import { HttpInterceptorFn } from '@angular/common/http';

const oidc = 'http://localhost:8180/realms/aquawise/protocol/openid-connect/';
const client = 'aquawise-angular';
const redirect = location.origin + '/live';
const encode = (bytes: Uint8Array) => btoa(String.fromCharCode(...bytes)).replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '');
export const account = signal(sessionStorage.getItem('user') ?? '');
export const loginError = signal('');
export function token(): string {
  if (Number(sessionStorage.getItem('expires')) <= Date.now()) return '';
  return sessionStorage.getItem('access') ?? '';
}
export const bearer: HttpInterceptorFn = (req, next) =>
  next(req.url.startsWith('/api/') && token() ? req.clone({setHeaders: {Authorization: 'Bearer ' + token()}}) : req);

export async function signIn(returnTo = '/live') {
  const verifier = encode(crypto.getRandomValues(new Uint8Array(48)));
  const state = crypto.randomUUID();
  sessionStorage.setItem('verifier', verifier);
  sessionStorage.setItem('state', state);
  sessionStorage.setItem('returnTo', returnTo);
  const challenge = encode(new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier))));
  location.assign(oidc + 'auth?' + new URLSearchParams({
    client_id: client, redirect_uri: redirect, scope: 'openid profile', response_type: 'code',
    state, code_challenge: challenge, code_challenge_method: 'S256'
  }));
}

export async function finishLogin() {
  const params = new URLSearchParams(location.search);
  if (!params.has('code') && !params.has('error')) {
    if (!token()) account.set('');
    return;
  }
  history.replaceState(null, '', '/live');
  const verifier = sessionStorage.getItem('verifier');
  const state = sessionStorage.getItem('state');
  sessionStorage.removeItem('verifier');
  sessionStorage.removeItem('state');
  const returnTo = sessionStorage.getItem('returnTo') ?? '/live';
  sessionStorage.removeItem('returnTo');
  try {
    if (!state || !verifier || params.get('state') !== state || !params.has('code')) throw Error();
    const response = await fetch(oidc + 'token', {method: 'POST', body: new URLSearchParams({
      grant_type: 'authorization_code', client_id: client, redirect_uri: redirect,
      code_verifier: verifier, code: params.get('code')!
    })});
    if (!response.ok) throw Error();
    const data = await response.json();
    const info = await fetch(oidc + 'userinfo', {headers: {Authorization: 'Bearer ' + data.access_token}});
    if (!info.ok) throw Error();
    const user = await info.json();
    sessionStorage.setItem('access', data.access_token);
    sessionStorage.setItem('idToken', data.id_token);
    sessionStorage.setItem('expires', String(Date.now() + data.expires_in * 1000));
    sessionStorage.setItem('user', user.preferred_username);
    account.set(user.preferred_username);
    history.replaceState(null, '', returnTo);
  } catch {
    loginError.set('Sign-in did not complete. Try again with Keycloak.');
  }
}

export function signOut() {
  const id = sessionStorage.getItem('idToken');
  for (const key of ['user', 'access', 'expires', 'selectedPlot', 'idToken']) sessionStorage.removeItem(key);
  location.assign(oidc + 'logout?' + new URLSearchParams({
    client_id: client, id_token_hint: id ?? '', post_logout_redirect_uri: location.origin + '/'
  }));
}
