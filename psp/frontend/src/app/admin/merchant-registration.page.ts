import { Component, DestroyRef, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { apiError } from '../core/api-errors';
import { PortalApi } from '../core/portal-api.service';
import { MerchantRegistered } from '../core/portal.models';

@Component({
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <a class="table-link back-link" routerLink="/admin/merchants">← PSP klijenti</a>
    <div class="page-heading">
      <div><h1>Registracija klijenta</h1><p class="muted">Kreirajte klijenta i nalog njegovog predstavnika.</p></div>
    </div>
    <section class="card narrow">
      @if (registered(); as result) {
        <p class="notice success" role="status">Klijent {{ result.name }} je registrovan.</p>
        <dl class="facts"><div><dt>Email predstavnika</dt><dd>{{ result.email }}</dd></div></dl>
        <div class="secret-box">
          <strong>Privremena lozinka</strong>
          <code>{{ result.temporaryPassword }}</code>
          <p>Sačuvajte je za sigurnu dostavu predstavniku. Biće dostupna samo na ovom prikazu.</p>
        </div>
        <div class="actions">
          <a class="button primary" [routerLink]="['/admin/merchants', result.merchantId]">Otvori detalje</a>
          <button class="button secondary" type="button" (click)="registered.set(null)">Registruj sledećeg</button>
        </div>
      } @else {
        @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }
        <form class="form-grid" [formGroup]="form" (ngSubmit)="submit()">
          <label>Naziv klijenta
            <input formControlName="name" maxlength="160" required>
          </label>
          @if (form.controls.name.touched && (form.controls.name.invalid || !form.controls.name.value.trim())) {
            <small class="field-error">Unesite naziv klijenta.</small>
          }
          <label>Email predstavnika
            <input type="email" formControlName="email" maxlength="254" required>
          </label>
          @if (form.controls.email.touched && form.controls.email.invalid) {
            <small class="field-error">Unesite ispravnu email adresu.</small>
          }
          <label>Početna metoda plaćanja
            <select formControlName="initialMethod">
              <option value="">Automatski izbor PSP-a</option>
              <option value="CARD">Platna kartica (CARD)</option>
              <option value="QR">QR plaćanje (QR)</option>
            </select>
          </label>
          <div class="actions">
            <button class="button primary" type="submit" [disabled]="busy()">
              @if (busy()) { <span class="spinner" aria-hidden="true"></span> Registracija… }
              @else { Registruj klijenta }
            </button>
            <a class="button secondary" routerLink="/admin/merchants">Otkaži</a>
          </div>
        </form>
      }
    </section>
  `,
})
export class MerchantRegistrationPage {
  private readonly api = inject(PortalApi);
  private readonly destroyRef = inject(DestroyRef);
  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    name: ['', [Validators.required, Validators.maxLength(160)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    initialMethod: this.builder.control<'' | 'CARD' | 'QR'>(''),
  });
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly registered = signal<MerchantRegistered | null>(null);

  protected submit(): void {
    if (this.busy() || this.registered()) return;
    const { name, email, initialMethod } = this.form.getRawValue();
    if (this.form.invalid || !name.trim()) {
      this.form.markAllAsTouched();
      return;
    }
    this.error.set('');
    this.busy.set(true);
    this.api.register({ name: name.trim(), email, initialPaymentMethod: initialMethod || undefined })
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.busy.set(false)))
      .subscribe({
        next: (result) => {
          this.form.reset();
          this.registered.set(result);
        },
        error: (error: unknown) => this.error.set(apiError(error)),
      });
  }
}
