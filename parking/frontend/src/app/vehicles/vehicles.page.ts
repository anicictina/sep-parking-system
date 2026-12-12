import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { ReactiveFormsModule, NonNullableFormBuilder, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ParkingApi } from '../core/parking-api.service';
import { AuthService } from '../core/auth.service';
import { Vehicle } from '../core/parking.models';
import { apiError } from '../core/api-errors';

const REMINDER_OPTIONS = [2, 5, 10, 15];

@Component({
  imports: [ReactiveFormsModule],
  template: `
    <div class="page-heading">
      <div>
        <h1>Moja vozila</h1>
        <p class="secondary">Registruj jedno ili više vozila kako bi mogao da pokreneš parking sesiju.</p>
      </div>
    </div>

    @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }

    <div class="card-grid">
      <section class="card-soft stack">
        <div class="actions between">
          <h2>Registrovana vozila</h2>
        </div>
        @if (loading()) {
          <p class="loading"><span class="spinner" aria-hidden="true"></span> Učitavanje…</p>
        } @else if (vehicles().length === 0) {
          <p class="muted">Još uvek nemaš registrovano vozilo.</p>
        } @else {
          <ul class="item-list">
            @for (vehicle of vehicles(); track vehicle.id) {
              <li>
                <span class="plate-tag">{{ vehicle.licensePlate }}</span>
                <span class="muted" style="flex:1">registrovano</span>
                <button class="btn btn-ghost btn-compact" type="button" (click)="remove(vehicle)"
                        [disabled]="removing() === vehicle.id">
                  @if (removing() === vehicle.id) { <span class="spinner" aria-hidden="true"></span> }
                  Ukloni
                </button>
              </li>
            }
          </ul>
        }

        <form [formGroup]="form" (ngSubmit)="submit()" class="actions" style="align-items:flex-start">
          <label class="field" style="flex:1 1 12rem">Dodaj vozilo
            <input type="text" formControlName="licensePlate" maxlength="16" placeholder="BG123-AB" required>
          </label>
          <button class="btn btn-primary" type="submit" [disabled]="busy()" style="margin-top:1.55rem">
            @if (busy()) { <span class="spinner" aria-hidden="true"></span> Dodavanje… }
            @else { + Dodaj }
          </button>
        </form>
        @if (form.controls.licensePlate.touched && form.controls.licensePlate.invalid) {
          <small class="field-error">Unesi registarsku oznaku (2–16 znakova).</small>
        }
      </section>

      <section class="card-soft stack">
        <h2>Podsetnik pre isteka</h2>
        <p class="secondary">Obaveštenje sadrži vozilo, zonu i vreme isteka, uz opciju produženja (kad je dozvoljeno).</p>
        <div class="pill-pick">
          @for (minutes of reminderOptions; track minutes) {
            <button type="button" [class.selected]="notifyMinutes() === minutes" [disabled]="savingReminder()"
                    (click)="setReminder(minutes)">{{ minutes }} min</button>
          }
        </div>
        @if (reminderSaved()) { <small class="secondary">Sačuvano.</small> }
      </section>
    </div>
  `,
})
export class VehiclesPage implements OnInit {
  private readonly api = inject(ParkingApi);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly vehicles = signal<Vehicle[]>([]);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly removing = signal<string | null>(null);
  protected readonly error = signal('');
  protected readonly reminderOptions = REMINDER_OPTIONS;
  protected readonly savingReminder = signal(false);
  protected readonly reminderSaved = signal(false);
  protected readonly form = inject(NonNullableFormBuilder).group({
    licensePlate: ['', [Validators.required, Validators.maxLength(16)]],
  });

  protected readonly notifyMinutes = () => this.auth.user()?.notifyMinutesBeforeExpiry ?? 5;

  ngOnInit(): void {
    this.reload();
  }

  protected submit(): void {
    if (this.busy() || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.error.set('');
    const { licensePlate } = this.form.getRawValue();
    this.api.addVehicle(licensePlate).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => {
          this.form.reset({ licensePlate: '' });
          this.reload();
        },
        error: (error: unknown) => this.error.set(apiError(error)),
      });
  }

  protected remove(vehicle: Vehicle): void {
    if (this.removing()) return;
    this.removing.set(vehicle.id);
    this.api.deleteVehicle(vehicle.id).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.removing.set(null)))
      .subscribe({
        next: () => this.vehicles.update((list) => list.filter((item) => item.id !== vehicle.id)),
        error: (error: unknown) => this.error.set(apiError(error)),
      });
  }

  protected setReminder(minutes: number): void {
    if (this.savingReminder() || this.notifyMinutes() === minutes) return;
    this.savingReminder.set(true);
    this.reminderSaved.set(false);
    this.api.updateNotifyPreference(minutes).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.savingReminder.set(false)))
      .subscribe({
        next: (user) => { this.auth.updateUser(user); this.reminderSaved.set(true); },
        error: (error: unknown) => this.error.set(apiError(error)),
      });
  }

  private reload(): void {
    this.loading.set(true);
    this.api.vehicles().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.loading.set(false)))
      .subscribe({
        next: (vehicles) => this.vehicles.set(vehicles),
        error: (error: unknown) => this.error.set(apiError(error)),
      });
  }
}
