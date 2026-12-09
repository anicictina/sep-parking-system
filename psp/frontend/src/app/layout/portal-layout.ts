import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService, portalHome } from '../core/auth.service';

@Component({
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    @if (auth.user(); as user) {
      <a href="#portal-content" class="skip-link">Pređi na sadržaj</a>
      <div class="portal-layout">
        <aside class="sidebar">
          <a class="brand" [routerLink]="home(user)"><span class="brand-icon" aria-hidden="true">P</span> PSP Dashboard</a>
          <nav aria-label="Navigacija portala">
            @if (user.role === 'SUPER_ADMIN') {
              <a routerLink="/admin/merchants" routerLinkActive="selected" [routerLinkActiveOptions]="{ exact: true }"
                 ariaCurrentWhenActive="page">PSP klijenti</a>
              <a routerLink="/admin/merchants/new" routerLinkActive="selected" ariaCurrentWhenActive="page">Novi klijent</a>
            } @else {
              <a routerLink="/merchant/profile" routerLinkActive="selected" ariaCurrentWhenActive="page">Pregled klijenta</a>
              <a routerLink="/merchant/methods" routerLinkActive="selected" ariaCurrentWhenActive="page">Metode plaćanja</a>
              <a routerLink="/merchant/integration" routerLinkActive="selected" ariaCurrentWhenActive="page">Integracija</a>
            }
          </nav>
        </aside>
        <div class="portal-main">
          <header class="topbar">
            <strong>{{ user.role === 'SUPER_ADMIN' ? 'Administratorski portal' : 'Klijentski portal' }}</strong>
            <div class="topbar-account">
              <span>{{ user.email }}</span>
              <button class="button secondary" type="button" (click)="auth.logout()">Odjavi se</button>
            </div>
          </header>
          <main class="page" id="portal-content" tabindex="-1">
            @if (auth.notice()) {
              <div class="notice success actions between" role="status">
                <span>{{ auth.notice() }}</span>
                <button class="button plain compact" type="button" (click)="auth.notice.set('')">Zatvori</button>
              </div>
            }
            <router-outlet />
          </main>
        </div>
      </div>
    }
  `,
})
export class PortalLayout {
  protected readonly auth = inject(AuthService);
  protected readonly home = portalHome;
}
