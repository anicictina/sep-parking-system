import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { apiError } from '../core/api-errors';
import { PortalApi } from '../core/portal-api.service';
import { MerchantSummary } from '../core/portal.models';

@Component({
  imports: [DatePipe, RouterLink],
  template: `
    <div class="page-heading">
      <div><h1>PSP klijenti</h1><p class="muted">Pregled registrovanih klijenata i njihovih naloga.</p></div>
      <a class="button primary" routerLink="/admin/merchants/new">Registruj klijenta</a>
    </div>
    <section class="card" aria-label="Registrovani klijenti">
      @if (error()) {
        <p class="notice error" role="alert">{{ error() }}</p>
        <button class="button secondary" type="button" (click)="load()">Pokušaj ponovo</button>
      } @else if (merchants(); as list) {
        <div class="table-wrap">
          <table>
            <thead><tr><th scope="col">Naziv klijenta</th><th scope="col">Datum registracije</th><th scope="col">Detalji</th></tr></thead>
            <tbody>
              @for (merchant of list; track merchant.id) {
                <tr>
                  <td><strong>{{ merchant.name }}</strong></td>
                  <td>{{ merchant.createdAt | date:'dd.MM.yyyy. HH:mm' }}</td>
                  <td><a class="table-link" [routerLink]="['/admin/merchants', merchant.id]" [attr.aria-label]="'Otvori detalje klijenta ' + merchant.name">Otvori detalje</a></td>
                </tr>
              } @empty {
                <tr><td colspan="3" class="muted">Još nema registrovanih klijenata.</td></tr>
              }
            </tbody>
          </table>
        </div>
      } @else {
        <p class="loading" role="status"><span class="spinner" aria-hidden="true"></span> Učitavanje klijenata…</p>
      }
    </section>
  `,
})
export class MerchantListPage {
  private readonly api = inject(PortalApi);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly merchants = signal<MerchantSummary[] | null>(null);
  protected readonly error = signal('');

  constructor() {
    this.load();
  }

  protected load(): void {
    this.error.set('');
    this.merchants.set(null);
    this.api.merchants().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (data) => this.merchants.set(data),
      error: (error: unknown) => this.error.set(apiError(error)),
    });
  }
}
