import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService, PARKING_HOME } from '../core/auth.service';

@Component({
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    @if (auth.user(); as user) {
      <a href="#app-content" class="skip-link">Pređi na sadržaj</a>
      <div class="app-shell">
        <div class="app-inner">
          <header class="topnav">
            <a class="brand" [routerLink]="home"><span class="brand-icon" aria-hidden="true">P</span>Parkiraj</a>
            <nav class="pill-tabs" aria-label="Navigacija aplikacije">
              <a routerLink="/app/start" routerLinkActive="selected" ariaCurrentWhenActive="page">Pokreni parking</a>
              <a routerLink="/app/active" routerLinkActive="selected" ariaCurrentWhenActive="page">Aktivne sesije</a>
              <a routerLink="/app/vehicles" routerLinkActive="selected" ariaCurrentWhenActive="page">Vozila</a>
              <a routerLink="/app/history" routerLinkActive="selected" ariaCurrentWhenActive="page">Istorija</a>
            </nav>
            <div class="topnav-account">
              <button class="btn btn-outline btn-compact" type="button" (click)="auth.logout()">Odjavi se</button>
              <span class="avatar" [title]="user.email">{{ initials(user.email) }}</span>
            </div>
          </header>

          <main id="app-content" tabindex="-1" class="stack">
            @if (auth.notice()) {
              <div class="notice success actions between" role="status">
                <span>{{ auth.notice() }}</span>
                <button class="btn btn-ghost btn-compact" type="button" (click)="auth.notice.set('')">Zatvori</button>
              </div>
            }
            <router-outlet />
          </main>
        </div>
      </div>
    }
  `,
})
export class AppLayout {
  protected readonly auth = inject(AuthService);
  protected readonly home = PARKING_HOME;

  protected initials(email: string): string {
    return email.slice(0, 2).toUpperCase();
  }
}
