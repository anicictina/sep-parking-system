import { Component, DestroyRef, inject, signal } from '@angular/core';
import { ReactiveFormsModule, NonNullableFormBuilder, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService, PARKING_HOME } from '../core/auth.service';
import { apiError } from '../core/api-errors';
import { newPasswordValidator } from '../core/form-validators';

@Component({
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <main class="auth-shell">
      <div class="auth-card">
        <a class="brand" routerLink="/login"><span class="brand-icon" aria-hidden="true">P</span>Parkiraj</a>
        <h1>Registracija</h1>
        <p class="secondary" style="margin-top:.4rem">Napravi nalog za par sekundi.</p>
        @if (error()) { <p class="notice error" role="alert" style="margin-top:1rem">{{ error() }}</p> }
        <form [formGroup]="form" (ngSubmit)="submit()">
          <label class="field">Email adresa
            <input type="email" formControlName="email" autocomplete="username" maxlength="254" required>
          </label>
          @if (form.controls.email.touched && form.controls.email.invalid) {
            <small class="field-error">Unesite ispravnu email adresu.</small>
          }
          <label class="field">Lozinka
            <input type="password" formControlName="password" autocomplete="new-password" maxlength="72" required>
          </label>
          <small class="hint">Najmanje 12 znakova.</small>
          @if (form.controls.password.touched && form.controls.password.invalid) {
            <small class="field-error">Lozinka mora imati najmanje 12 znakova (najviše 72 UTF-8 bajta).</small>
          }
          <button class="btn btn-primary btn-block" type="submit" [disabled]="busy()">
            @if (busy()) { <span class="spinner" aria-hidden="true"></span> Kreiranje naloga… }
            @else { Registruj se }
          </button>
        </form>
        <p class="auth-switch">Već imate nalog? <a routerLink="/login">Prijavite se</a></p>
      </div>
    </main>
  `,
})
export class RegisterPage {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    password: ['', [Validators.required, newPasswordValidator]],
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
    this.auth.register(email, password).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => void this.router.navigateByUrl(PARKING_HOME, { replaceUrl: true }),
        error: (error: unknown) => this.error.set(apiError(error)),
      });
  }
}
