import { Component, DestroyRef, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { AuthService, portalHome } from '../core/auth.service';
import { apiError } from '../core/api-errors';
import { newPasswordValidator } from '../core/form-validators';

@Component({
  imports: [ReactiveFormsModule],
  template: `
    <main class="auth-layout">
      <aside class="auth-brand">
        <div class="brand"><span class="brand-icon" aria-hidden="true">P</span> PSP Dashboard</div>
      </aside>
      <section class="auth-content">
        <div class="auth-card">
          <h1>Promena privremene lozinke</h1>
          <p class="muted">Postavite novu lozinku da biste pristupili portalu.</p>
          @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }
          <form class="form-grid" [formGroup]="form" (ngSubmit)="submit()">
            <label>Privremena lozinka
              <input type="password" formControlName="currentPassword" autocomplete="current-password" required maxlength="72">
            </label>
            @if (form.controls.currentPassword.touched && form.controls.currentPassword.invalid) {
              <small class="field-error">Unesite privremenu lozinku.</small>
            }
            <label>Nova lozinka
              <input type="password" formControlName="newPassword" autocomplete="new-password"
                     aria-describedby="password-policy" required maxlength="72">
            </label>
            <small id="password-policy" [class.field-error]="form.controls.newPassword.touched && form.controls.newPassword.invalid">
              Najmanje 15 znakova i najviše 72 UTF-8 bajta.
            </small>
            <label>Potvrda nove lozinke
              <input type="password" formControlName="confirmation" autocomplete="new-password" required maxlength="72">
            </label>
            @if (form.controls.confirmation.touched && form.hasError('confirmation')) {
              <small class="field-error">Nove lozinke se ne podudaraju.</small>
            }
            <div class="actions">
              <button class="button primary" type="submit" [disabled]="busy()">
                @if (busy()) { <span class="spinner" aria-hidden="true"></span> Čuvanje… }
                @else { Promeni lozinku }
              </button>
              <button class="button plain" type="button" (click)="auth.logout()">Odjavi se</button>
            </div>
          </form>
        </div>
      </section>
    </main>
  `,
})
export class ChangePasswordPage {
  protected readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly router = inject(Router);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly form = inject(NonNullableFormBuilder).group({
    currentPassword: ['', [Validators.required, Validators.maxLength(72)]],
    newPassword: ['', [Validators.required, newPasswordValidator]],
    confirmation: ['', Validators.required],
  }, {
    validators: (control) => control.get('newPassword')?.value === control.get('confirmation')?.value
      ? null : { confirmation: true },
  });

  protected submit(): void {
    if (this.busy()) return;
    this.error.set('');
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { currentPassword, newPassword } = this.form.getRawValue();
    if (currentPassword === newPassword) {
      this.error.set('Nova lozinka mora se razlikovati od privremene.');
      return;
    }
    this.busy.set(true);
    this.auth.changePassword(currentPassword, newPassword)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.busy.set(false)))
      .subscribe({
        next: ({ user }) => {
          this.form.reset();
          void this.router.navigateByUrl(portalHome(user), { replaceUrl: true });
        },
        error: (error: unknown) => this.error.set(apiError(error)),
      });
  }
}
