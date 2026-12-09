import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { FormControl, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize, map, Observable } from 'rxjs';
import { apiError } from '../core/api-errors';
import { httpsUrlValidator } from '../core/form-validators';
import { PortalApi } from '../core/portal-api.service';
import { IntegrationStatus, IntegrationUrls } from '../core/portal.models';

@Component({
  imports: [DatePipe, ReactiveFormsModule],
  template: `
    <div class="page-heading">
      <div><h1>Integracija</h1><p class="muted">Pristupni podaci i povratne adrese za vaš sistem.</p></div>
    </div>
    @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }
    @if (success()) { <p class="notice success" role="status">{{ success() }}</p> }
    @if (integration(); as status) {
      <div class="card-grid">
        <section class="card">
          <div class="actions between">
            <h2>Kredencijali</h2><span class="badge" [class.good]="status.status === 'ACTIVE'">{{ statuses[status.status] }}</span>
          </div>
          <dl class="facts">
            <div><dt>Identifikator klijenta</dt><dd class="mono">{{ status.merchantId }}</dd></div>
            @if (status.apiKeyId) {
              <div><dt>Javni ID API ključa</dt><dd class="mono">{{ status.apiKeyId }}</dd></div>
              <div><dt>Izdato</dt><dd>{{ status.createdAt | date:'dd.MM.yyyy. HH:mm' }}</dd></div>
            }
          </dl>
          @if (secret(); as value) {
            <div class="secret-box">
              <strong>API tajna</strong>
              <code>{{ value }}</code>
              <p>Sačuvajte tajnu u sigurnom skladištu svog sistema. Dostupna je samo na ovom prikazu.</p>
              <button class="button secondary compact" type="button" (click)="secret.set(null)">Sakrij tajnu</button>
            </div>
          }
        </section>
        <section class="card">
          <h2>Integracione adrese</h2>
          <p class="muted">Koristite HTTPS adrese svog sistema, bez pristupnih tajni.</p>
          <form class="form-grid" [formGroup]="form" (ngSubmit)="save()">
            @for (field of fields; track field.key) {
              <label>{{ field.label }}
                <input type="url" [id]="field.key" [formControlName]="field.key" maxlength="2048" required>
              </label>
              @if (form.controls[field.key].touched && form.controls[field.key].invalid) {
                <small class="field-error">Unesite ispravnu HTTPS adresu bez korisničkih podataka i fragmenta.</small>
              }
            }
            <div class="actions">
              <button class="button primary" type="submit" [disabled]="busy()">
                @if (busy()) { <span class="spinner" aria-hidden="true"></span> Čuvanje… }
                @else { {{ status.status === 'NOT_CONFIGURED' ? 'Izdaj API kredencijale' : 'Sačuvaj adrese' }} }
              </button>
              @if (error()) {
                <button class="button secondary" type="button" [disabled]="busy()" (click)="load()">Učitaj trenutno stanje</button>
              }
            </div>
          </form>
        </section>
      </div>
    } @else if (error()) {
      <button class="button secondary" type="button" (click)="load()">Pokušaj ponovo</button>
    } @else { <p class="loading" role="status"><span class="spinner" aria-hidden="true"></span> Učitavanje integracije…</p> }
  `,
})
export class IntegrationPage {
  private readonly api = inject(PortalApi);
  private readonly destroyRef = inject(DestroyRef);
  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly integration = signal<IntegrationStatus | null>(null);
  protected readonly secret = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly success = signal('');
  protected readonly statuses: Record<IntegrationStatus['status'], string> = {
    NOT_CONFIGURED: 'Nije podešena',
    ACTIVE: 'Aktivna',
    REVOKED: 'Opozvana',
  };
  protected readonly fields: { key: keyof IntegrationUrls; label: string }[] = [
    { key: 'callbackUrl', label: 'Callback URL' },
    { key: 'successUrl', label: 'URL za uspešno plaćanje' },
    { key: 'failedUrl', label: 'URL za neuspešno plaćanje' },
    { key: 'errorUrl', label: 'URL za grešku ili prekid' },
  ];
  protected readonly form = this.builder.group({
    callbackUrl: this.urlControl(),
    successUrl: this.urlControl(),
    failedUrl: this.urlControl(),
    errorUrl: this.urlControl(),
  });

  constructor() {
    this.load();
  }

  protected load(): void {
    this.error.set('');
    this.secret.set(null);
    this.integration.set(null);
    this.api.integration().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (status) => {
        this.integration.set(status);
        if (status.urls) this.form.reset(status.urls);
      },
      error: (error: unknown) => this.error.set(apiError(error)),
    });
  }

  protected save(): void {
    const status = this.integration();
    if (!status || this.busy()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.error.set('');
    this.success.set('');
    this.busy.set(true);
    const urls = this.form.getRawValue();
    const issuing = status.status === 'NOT_CONFIGURED';
    const request: Observable<{ integration: IntegrationStatus; apiSecret: string | null }> = issuing
      ? this.api.issueIntegration(urls)
      : this.api.updateIntegration(urls).pipe(map((integration) => ({ integration, apiSecret: null })));

    request.pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.busy.set(false))).subscribe({
      next: ({ integration, apiSecret }) => {
        this.integration.set(integration);
        if (apiSecret) this.secret.set(apiSecret);
        if (integration.urls) this.form.reset(integration.urls);
        this.success.set(issuing ? 'API kredencijali su izdati.' : 'Integracione adrese su sačuvane.');
      },
      error: (error: unknown) => this.error.set(apiError(error)),
    });
  }

  private urlControl(): FormControl<string> {
    return this.builder.control('', [Validators.required, Validators.maxLength(2048), httpsUrlValidator]);
  }
}
