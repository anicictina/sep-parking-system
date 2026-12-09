import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { apiError } from '../core/api-errors';
import { AuthService } from '../core/auth.service';
import { PortalApi } from '../core/portal-api.service';
import { MerchantSummary } from '../core/portal.models';

@Component({
  imports: [DatePipe, RouterLink],
  template: `
    <div class="page-heading"><div><h1>Pregled klijenta</h1><p class="muted">Podaci o vašoj organizaciji i nalogu.</p></div></div>
    @if (error()) {
      <p class="notice error" role="alert">{{ error() }}</p>
      <button class="button secondary" type="button" (click)="load()">Pokušaj ponovo</button>
    } @else if (profile(); as merchant) {
      <div class="card-grid">
        <section class="card">
          <h2>{{ merchant.name }}</h2>
          <dl class="facts">
            <div><dt>Identifikator klijenta</dt><dd class="mono">{{ merchant.id }}</dd></div>
            <div><dt>Datum registracije</dt><dd>{{ merchant.createdAt | date:'dd.MM.yyyy. HH:mm' }}</dd></div>
          </dl>
        </section>
        <section class="card">
          <h2>Moj nalog</h2>
          <dl class="facts"><div><dt>Email adresa</dt><dd>{{ auth.user()?.email }}</dd></div></dl>
          <div class="actions">
            <a class="button secondary" routerLink="/merchant/methods">Metode plaćanja</a>
            <a class="button secondary" routerLink="/merchant/integration">Integracija</a>
          </div>
        </section>
      </div>
    } @else { <p class="loading" role="status"><span class="spinner" aria-hidden="true"></span> Učitavanje profila…</p> }
  `,
})
export class ProfilePage {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(PortalApi);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly profile = signal<MerchantSummary | null>(null);
  protected readonly error = signal('');

  constructor() {
    this.load();
  }

  protected load(): void {
    this.error.set('');
    this.api.profile().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (data) => this.profile.set(data),
      error: (error: unknown) => this.error.set(apiError(error)),
    });
  }
}
