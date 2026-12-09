import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { catchError, of, switchMap } from 'rxjs';
import { apiError } from '../core/api-errors';
import { PortalApi } from '../core/portal-api.service';
import { MerchantDetails, PAYMENT_LABELS } from '../core/portal.models';

@Component({
  imports: [DatePipe, RouterLink],
  template: `
    <a class="table-link back-link" routerLink="/admin/merchants">← PSP klijenti</a>
    @if (error()) {
      <p class="notice error" role="alert">{{ error() }}</p>
    } @else if (details(); as detail) {
      <div class="page-heading"><h1>{{ detail.merchant.name }}</h1></div>
      <div class="card-grid">
        <section class="card">
          <h2>Podaci o klijentu</h2>
          <dl class="facts">
            <div><dt>Identifikator klijenta</dt><dd class="mono">{{ detail.merchant.id }}</dd></div>
            <div><dt>Datum registracije</dt><dd>{{ detail.merchant.createdAt | date:'dd.MM.yyyy. HH:mm' }}</dd></div>
          </dl>
        </section>
        <section class="card">
          <h2>Aktivne metode plaćanja</h2>
          <ul class="item-list">
            @for (method of detail.activePaymentMethods; track method.code) {
              <li><span>{{ labels[method.code] }}</span>
                <span class="badge" [class.good]="method.available">
                  {{ method.available ? 'Dostupna' : 'Globalno nedostupna' }}
                </span>
              </li>
            } @empty { <li class="muted">Nema aktivnih pretplata.</li> }
          </ul>
        </section>
      </div>
      <section class="card">
        <h2>Predstavnici klijenta</h2>
        <div class="table-wrap">
          <table>
            <thead><tr><th scope="col">Email adresa</th><th scope="col">Status naloga</th><th scope="col">Prva prijava</th></tr></thead>
            <tbody>
              @for (user of detail.representatives; track user.id) {
                <tr>
                  <td>{{ user.email }}</td>
                  <td><span class="badge" [class.good]="user.status === 'ACTIVE'">{{ user.status === 'ACTIVE' ? 'Aktivan' : 'Deaktiviran' }}</span></td>
                  <td>{{ user.mustChangePassword ? 'Čeka promenu lozinke' : 'Lozinka promenjena' }}</td>
                </tr>
              } @empty { <tr><td colspan="3" class="muted">Nema naloga predstavnika.</td></tr> }
            </tbody>
          </table>
        </div>
      </section>
    } @else { <p class="loading" role="status"><span class="spinner" aria-hidden="true"></span> Učitavanje detalja…</p> }
  `,
})
export class MerchantDetailsPage {
  private readonly api = inject(PortalApi);
  protected readonly details = signal<MerchantDetails | null>(null);
  protected readonly error = signal('');
  protected readonly labels = PAYMENT_LABELS;

  constructor() {
    inject(ActivatedRoute).paramMap.pipe(
      switchMap((params) => {
        const id = params.get('id');
        this.details.set(null);
        this.error.set('');
        if (!id) {
          this.error.set('Nedostaje identifikator klijenta.');
          return of(null);
        }
        return this.api.merchant(id).pipe(catchError((error: unknown) => {
          this.error.set(apiError(error));
          return of(null);
        }));
      }),
      takeUntilDestroyed(),
    ).subscribe((detail) => this.details.set(detail));
  }
}
