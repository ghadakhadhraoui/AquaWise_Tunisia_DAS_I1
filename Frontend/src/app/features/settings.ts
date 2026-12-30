import { Component, inject } from '@angular/core';
import { account, signOut } from '../core/login';
import { ThemeChoice, ThemeService } from '../core/theme';
import { Card, Heading } from '../shared/presentation';
import { SignIn } from '../shared/sign-in';

@Component({
  imports: [Card, Heading, SignIn],
  template: `
    <aw-heading title="Settings" description="Appearance and account." />
    <aw-card title="Appearance" subtitle="Saved in this browser.">
      <div class="segmented" role="group" aria-label="Theme">
        @for (option of options; track option.id) {
          <button
            type="button"
            [attr.aria-pressed]="themes.choice() === option.id"
            (click)="themes.choose(option.id)"
          >
            {{ option.label }}
          </button>
        }
      </div>
      <p class="hint">
        @if (themes.choice() === 'system') {
          Follows your device, which uses the {{ themes.theme() }} theme now.
        } @else {
          AquaWise always uses the {{ themes.theme() }} theme.
        }
      </p>
    </aw-card>
    @if (account()) {
      <aw-card title="Account">
        <button card-actions type="button" class="btn" (click)="logout()">Sign out</button>
        <dl class="stats compact">
          <div>
            <dt>Signed in as</dt>
            <dd>{{ account() }}</dd>
          </div>
          <div>
            <dt>Time zone</dt>
            <dd>Africa/Tunis</dd>
          </div>
          <div>
            <dt>Units</dt>
            <dd>m² and m³</dd>
          </div>
        </dl>
      </aw-card>
    } @else {
      <aw-sign-in reason="Sign in to manage your account." />
    }
  `,
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: 20px;
      max-width: 760px;
    }
    .hint {
      margin-top: 10px;
      font-size: 13px;
    }
  `,
})
export class Settings {
  readonly account = account;
  readonly logout = signOut;
  readonly themes = inject(ThemeService);
  readonly options: { id: ThemeChoice; label: string }[] = [
    { id: 'light', label: 'Light' },
    { id: 'dark', label: 'Dark' },
    { id: 'system', label: 'Match device' },
  ];
}
