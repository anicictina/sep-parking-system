import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, EMPTY, finalize, tap } from 'rxjs';
import { apiError } from '../core/api-errors';
import { PortalApi } from '../core/portal-api.service';
import { PAYMENT_LABELS, PaymentCode, PaymentMethodState } from '../core/portal.models';

@Component({
  template: `
    <div class="page-heading">
      <div><h1>Metode plaćanja</h1><p class="muted">Upravljajte pretplatama na dostupne metode.</p></div>
    </div>
    @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }
    @if (success()) { <p class="notice success" role="status">{{ success() }}</p> }
    @if (confirm(); as method) {
      <section class="notice warning confirmation" aria-label="Potvrda deaktiviranja">
        <strong>Deaktivirati metodu {{ labels[method.code] }}?</strong>
        <div class="actions">
          <button class="button danger" type="button" (click)="update(method, false)">Potvrdi deaktiviranje</button>
          <button class="button secondary" type="button" (click)="confirm.set(null)">Otkaži</button>
        </div>
      </section>
    }
    @if (methods(); as list) {
      <section class="card" aria-label="Katalog metoda plaćanja">
        <div class="table-wrap">
          <table>
            <thead><tr><th scope="col">Metoda</th><th scope="col">Dostupnost</th><th scope="col">Pretplata</th><th scope="col">Radnja</th></tr></thead>
            <tbody>
              @for (method of list; track method.code) {
                <tr>
                  <td><strong>{{ labels[method.code] }}</strong><small class="cell-note">{{ method.code }}</small></td>
                  <td><span class="badge" [class.good]="method.available">{{ method.available ? 'Dostupna' : 'Nedostupna' }}</span></td>
                  <td><span class="badge" [class.good]="method.active">
                    {{ method.active ? 'Aktivna' : (method.subscribed ? 'Neaktivna' : 'Bez pretplate') }}
                  </span></td>
                  <td>
                    @if (method.active || method.available) {
                      <button class="button secondary compact" type="button"
                              [attr.aria-label]="(method.active ? 'Deaktiviraj ' : 'Aktiviraj ') + labels[method.code]"
                              [disabled]="!!busy() || !!confirm()" (click)="select(method)">
                        @if (busy() === method.code) { <span class="spinner" aria-hidden="true"></span> Obrada… }
                        @else { {{ method.active ? 'Deaktiviraj' : 'Aktiviraj' }} }
                      </button>
                    } @else { <span class="muted">—</span> }
                  </td>
                </tr>
              } @empty { <tr><td colspan="4" class="muted">Katalog je prazan.</td></tr> }
            </tbody>
          </table>
        </div>
      </section>
    } @else if (error()) {
      <button class="button secondary" type="button" (click)="load()">Pokušaj ponovo</button>
    } @else { <p class="loading" role="status"><span class="spinner" aria-hidden="true"></span> Učitavanje metoda…</p> }
  `,
})
export class MethodsPage {
  private readonly api = inject(PortalApi);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly labels = PAYMENT_LABELS;
  protected readonly methods = signal<PaymentMethodState[] | null>(null);
  protected readonly busy = signal<PaymentCode | null>(null);
  protected readonly confirm = signal<PaymentMethodState | null>(null);
  protected readonly error = signal('');
  protected readonly success = signal('');

  constructor() {
    this.load();
  }

  protected load(): void {
    this.error.set('');
    this.api.catalog().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (data) => this.methods.set(data),
      error: (error: unknown) => this.error.set(apiError(error)),
    });
  }

  protected select(method: PaymentMethodState): void {
    this.error.set('');
    this.success.set('');
    if (!method.active) {
      this.update(method, true);
    } else {
      this.confirm.set(method);
    }
  }

  protected update(method: PaymentMethodState, active: boolean): void {
    if (this.busy()) return;
    this.confirm.set(null);
    this.busy.set(method.code);
    this.api.updateMethod(method.code, active).pipe(
        tap((updated) => {
          this.methods.update((list) => list?.map((item) => item.code === updated.code ? updated : item) ?? null);
          this.success.set(`Metoda ${this.labels[method.code]} je ${active ? 'aktivirana' : 'deaktivirana'}.`);
        }),
        catchError((error: unknown) => {
          this.error.set(apiError(error));
          if (!(error instanceof HttpErrorResponse) || error.status !== 409) return EMPTY;
          return this.api.catalog().pipe(
            tap((data) => this.methods.set(data)),
            catchError(() => EMPTY),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.busy.set(null)),
      ).subscribe();
  }
}
