import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ParkingApi } from '../core/parking-api.service';
import { SessionResult } from '../core/parking.models';
import { apiError } from '../core/api-errors';

const MAX_ATTEMPTS = 10;
const RETRY_DELAY_MS = 3000;

/**
 * Javna stranica na koju PSP/banka preusmerava kupca (successUrl/failedUrl/errorUrl su sve ova ista ruta,
 * razlikovane samo informativnim "status" parametrom). Spec: "ne sme oslanjati se iskljucivo na redirect
 * korisnika" - zato se "status" iz URL-a NIKAD ne prikazuje kao konacan ishod, vec sluzi samo za trenutnu
 * poruku dok se pravi, autoritativni status (dobijen direktno od backend-a, koji ga sam potvrdjuje kod PSP-a)
 * ne ucita. Token iz memorije je u ovom trenutku izgubljen (puna navigacija sa drugog origina), pa ova ruta
 * namerno koristi javnu "by-order" rutu umesto autentifikovanog API-ja.
 */
@Component({
  imports: [RouterLink, DatePipe],
  template: `
    <main class="auth-shell">
      <div class="auth-card" style="max-width:30rem">
        <a class="brand" routerLink="/login"><span class="brand-icon" aria-hidden="true">P</span>Parkiraj</a>

        @if (loading()) {
          <div class="stack" style="margin-top:1.4rem">
            <span class="status-icon pending"><span class="spinner" style="color:#F5C842;width:1.4rem;height:1.4rem" aria-hidden="true"></span></span>
            <h2>Proveravamo plaćanje…</h2>
            <p class="secondary">Ovo obično traje nekoliko sekundi.</p>
          </div>
        } @else if (error()) {
          <div class="stack" style="margin-top:1.4rem">
            <span class="status-icon error">✕</span>
            <h2>Greška</h2>
            <p class="notice error" role="alert">{{ error() }}</p>
            <a class="btn btn-primary btn-block" routerLink="/app/start">Nazad na početnu</a>
          </div>
        } @else if (result(); as result) {
          @switch (result.sessionStatus) {
            @case ('ACTIVE') {
              <div class="stack" style="margin-top:1.4rem">
                <span class="status-icon success">
                  <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="#1F6B40" stroke-width="2.4"
                       stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5"></path></svg>
                </span>
                <h2>Parking je aktivan</h2>
                <p class="secondary">Plaćanje je potvrđeno i sesija je pokrenuta.</p>
                <dl class="facts in-card">
                  <div><dt>Vozilo</dt><dd class="mono">{{ result.licensePlate }}</dd></div>
                  <div><dt>Zona</dt><dd>{{ result.zoneName }}</dd></div>
                  <div><dt>Važi</dt><dd>{{ result.startsAt | date: 'HH:mm' }} → {{ result.endsAt | date: 'HH:mm' }}</dd></div>
                  <div><dt>Iznos</dt><dd>{{ result.amount }} {{ result.currency }}</dd></div>
                </dl>
                <a class="btn btn-primary btn-block" routerLink="/app/active">Idi na moj parking</a>
              </div>
            }
            @case ('PAYMENT_FAILED') {
              <div class="stack" style="margin-top:1.4rem">
                <span class="status-icon error">
                  <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#9A3412" stroke-width="2.4"
                       stroke-linecap="round" aria-hidden="true"><path d="M7 7l10 10M17 7L7 17"></path></svg>
                </span>
                <h2>Plaćanje nije uspelo</h2>
                <p class="secondary">Parking sesija nije aktivirana i ništa ti nije naplaćeno.</p>
                <a class="btn btn-primary btn-block" routerLink="/app/start">Pokušaj ponovo</a>
              </div>
            }
            @default {
              <div class="stack" style="margin-top:1.4rem">
                <span class="status-icon pending">
                  <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="#F5C842" stroke-width="2.2"
                       stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="8"></circle><path d="M12 7.5V12l3 2"></path></svg>
                </span>
                <h2>Čekamo potvrdu</h2>
                <p class="secondary">Status plaćanja još nije konačan. Proveri ponovo za trenutak.</p>
                <button class="btn btn-outline-dark btn-block" type="button" (click)="retry()">Proveri ponovo</button>
              </div>
            }
          }
        }
      </div>
    </main>
  `,
})
export class ResultPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly api = inject(ParkingApi);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly loading = signal(true);
  protected readonly error = signal('');
  protected readonly result = signal<SessionResult | null>(null);
  private merchantOrderId = '';
  private attempts = 0;

  ngOnInit(): void {
    this.merchantOrderId = this.route.snapshot.queryParamMap.get('merchantOrderId') ?? '';
    if (!this.merchantOrderId) {
      this.loading.set(false);
      this.error.set('Nedostaje identifikator naloga u povratnoj adresi.');
      return;
    }
    this.poll();
  }

  protected retry(): void {
    this.attempts = 0;
    this.loading.set(true);
    this.poll();
  }

  private poll(): void {
    this.attempts++;
    this.api.sessionByOrder(this.merchantOrderId).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (result) => {
        this.result.set(result);
        this.loading.set(false);
        if (result.paymentStatus === 'PENDING' && this.attempts < MAX_ATTEMPTS) {
          setTimeout(() => this.poll(), RETRY_DELAY_MS);
        }
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.error.set(apiError(error));
      },
    });
  }
}
