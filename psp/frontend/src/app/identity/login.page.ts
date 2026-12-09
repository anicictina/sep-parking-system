import { Component, inject, signal } from '@angular/core';
import { ReactiveFormsModule, NonNullableFormBuilder, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DestroyRef } from '@angular/core';
import { AuthService, portalHome } from '../core/auth.service';
import { apiError } from '../core/api-errors';

@Component({
  imports: [ReactiveFormsModule],
  template: `
    <main class="auth-layout">
      <aside class="auth-brand">
        <div class="brand"><span class="brand-icon" aria-hidden="true">P</span> PSP Dashboard</div>
        <div class="auth-intro">
          <h2>Portal za elektronska plaćanja</h2>
          <p>Upravljanje PSP klijentima, metodama plaćanja i integracijama.</p>
        </div>
      </aside>
      <section class="auth-content">
        <div class="auth-card">
          <h1>Prijava</h1>
          <p class="muted">Pristupite svom PSP portalu.</p>
          @if (auth.notice()) { <p class="notice" role="status">{{ auth.notice() }}</p> }
          @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }
          <form class="form-grid" [formGroup]="form" (ngSubmit)="submit()">
            <label>Email adresa
              <input type="email" formControlName="email" autocomplete="username" maxlength="254" required>
            </label>
            @if (form.controls.email.touched && form.controls.email.invalid) {
              <small class="field-error">Unesite ispravnu email adresu.</small>
            }
            <label>Lozinka
              <input type="password" formControlName="password" autocomplete="current-password" maxlength="72" required>
            </label>
            @if (form.controls.password.touched && form.controls.password.invalid) {
              <small class="field-error">Unesite lozinku.</small>
            }
            <button class="button primary" type="submit" [disabled]="busy()">
              @if (busy()) { <span class="spinner" aria-hidden="true"></span> Prijavljivanje… }
              @else { Prijavi se }
            </button>
          </form>
        </div>
      </section>
    </main>
  `,
})
export class LoginPage {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    password: ['', [Validators.required, Validators.maxLength(72)]],
  });

  protected submit(): void {
    if (this.busy()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.error.set('');
    const { email, password } = this.form.getRawValue();
    this.auth.login(email, password).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.busy.set(false)))
      .subscribe({
        next: ({ user }) => {
          this.form.reset();
          void this.router.navigateByUrl(portalHome(user), { replaceUrl: true });
        },
        error: (error: unknown) => this.error.set(apiError(error)),
      });
  }
}
