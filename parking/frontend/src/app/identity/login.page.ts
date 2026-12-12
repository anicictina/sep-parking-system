import { Component, DestroyRef, inject, signal } from '@angular/core';
import { ReactiveFormsModule, NonNullableFormBuilder, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService, PARKING_HOME } from '../core/auth.service';
import { apiError } from '../core/api-errors';

@Component({
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <main class="auth-shell">
      <div class="auth-card">
        <a class="brand" routerLink="/login"><span class="brand-icon" aria-hidden="true">P</span>Parkiraj</a>
        <h1>Prijava</h1>
        <p class="secondary" style="margin-top:.4rem">Pristupi svom nalogu.</p>
        @if (auth.notice()) { <p class="notice" role="status" style="margin-top:1rem">{{ auth.notice() }}</p> }
        @if (error()) { <p class="notice error" role="alert" style="margin-top:1rem">{{ error() }}</p> }
        <form [formGroup]="form" (ngSubmit)="submit()">
          <label class="field">Email adresa
            <input type="email" formControlName="email" autocomplete="username" maxlength="254" required>
          </label>
          @if (form.controls.email.touched && form.controls.email.invalid) {
            <small class="field-error">Unesite ispravnu email adresu.</small>
          }
          <label class="field">Lozinka
            <input type="password" formControlName="password" autocomplete="current-password" maxlength="72" required>
          </label>
          @if (form.controls.password.touched && form.controls.password.invalid) {
            <small class="field-error">Unesite lozinku.</small>
          }
          <button class="btn btn-primary btn-block" type="submit" [disabled]="busy()">
            @if (busy()) { <span class="spinner" aria-hidden="true"></span> Prijavljivanje… }
            @else { Prijavi se }
          </button>
        </form>
        <p class="auth-switch">Nemate nalog? <a routerLink="/register">Registrujte se</a></p>
      </div>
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
        next: () => {
          this.form.reset();
          void this.router.navigateByUrl(PARKING_HOME, { replaceUrl: true });
        },
        error: (error: unknown) => this.error.set(apiError(error)),
      });
  }
}
