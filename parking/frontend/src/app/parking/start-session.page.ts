import { DecimalPipe } from '@angular/common';
import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { ReactiveFormsModule, NonNullableFormBuilder, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { ParkingApi } from '../core/parking-api.service';
import { Vehicle, Zone } from '../core/parking.models';
import { apiError } from '../core/api-errors';

/** Nekoliko smislenih pill-opcija trajanja u granicama zone (min, ~1/3, ~2/3, max), umesto fiksnih vrednosti -
 * svaka zona ima drugaciji dozvoljeni opseg. */
function durationOptions(min: number, max: number): number[] {
  const round15 = (value: number) => Math.round(value / 15) * 15;
  const options = new Set<number>([min, max, round15(min + (max - min) / 3), round15(min + (2 * (max - min)) / 3)]);
  return [...options].filter((value) => value >= min && value <= max).sort((a, b) => a - b);
}

@Component({
  imports: [ReactiveFormsModule, RouterLink, DecimalPipe],
  template: `
    <div class="page-heading">
      <div>
        <h1>Pokreni parking</h1>
        <p class="secondary">Izaberi zonu, vozilo i trajanje. Cena se obračunava automatski, pre plaćanja.</p>
      </div>
    </div>

    @if (loading()) {
      <p class="loading"><span class="spinner" aria-hidden="true"></span> Učitavanje zona i vozila…</p>
    } @else if (vehicles().length === 0) {
      <p class="notice warning">Nemaš registrovano nijedno vozilo. <a routerLink="/app/vehicles">Dodaj vozilo</a>
        pre pokretanja parkinga.</p>
    } @else {
      <div class="card-grid" style="align-items:flex-start">
        <section class="stack" style="flex:2 1 420px">
          <h2>Parking zone</h2>
          <div class="card-grid">
            @for (zone of zones(); track zone.id) {
              <article class="card stack" [style.border-color]="selectedZone()?.id === zone.id ? 'var(--ink)' : ''">
                <div class="actions between">
                  <span class="badge badge-neutral">{{ zone.name }}</span>
                  <span class="muted" style="font-size:.82rem">{{ zone.billingStartTime.slice(0,5) }}–{{ zone.billingEndTime.slice(0,5) }}</span>
                </div>
                <div><span class="num" style="font-size:1.7rem;font-weight:600">{{ zone.pricePerHour }}</span>
                  <span class="muted"> {{ zone.currency }}/h</span></div>
                <ul style="margin:0;padding:0;list-style:none;font-size:.85rem;color:var(--ink-secondary);display:flex;flex-direction:column;gap:.3rem">
                  <li>Trajanje: {{ zone.minDurationMinutes }}–{{ zone.maxDurationMinutes }} min</li>
                  <li>Produženje: {{ zone.extensionsAllowed ? 'dozvoljeno' : 'nije dozvoljeno' }}</li>
                </ul>
              </article>
            }
          </div>
        </section>

        <section class="card-dark stack" style="flex:1 1 320px">
          @if (error()) { <p class="notice error" role="alert" style="background:#2a1414;border-color:#5a2a2a;color:#f3b3b3">{{ error() }}</p> }
          <form [formGroup]="form" (ngSubmit)="submit()" class="stack on-dark">
            <h2>Nova sesija</h2>
            <label class="field on-dark">Vozilo
              <select formControlName="vehicleId" required>
                <option value="" disabled>Izaberi vozilo</option>
                @for (vehicle of vehicles(); track vehicle.id) {
                  <option [value]="vehicle.id">{{ vehicle.licensePlate }}</option>
                }
              </select>
            </label>
            <label class="field on-dark">Zona
              <select formControlName="zoneId" required>
                <option value="" disabled>Izaberi zonu</option>
                @for (zone of zones(); track zone.id) {
                  <option [value]="zone.id">{{ zone.name }}</option>
                }
              </select>
            </label>

            @if (selectedZone(); as zone) {
              <div class="field on-dark">Trajanje
                <div class="pill-pick">
                  @for (option of durationChoices(); track option) {
                    <button type="button" [class.selected]="form.controls.durationMinutes.value === option"
                            (click)="pickDuration(option)">{{ formatDuration(option) }}</button>
                  }
                </div>
              </div>
            }

            @if (pricePreview(); as price) {
              <div class="price-row">
                <span class="muted">Ukupno</span>
                <span class="price-value">{{ price | number: '1.2-2' }} {{ selectedZone()?.currency }}</span>
              </div>
            }

            <button class="btn btn-accent btn-block" type="submit" [disabled]="busy() || form.invalid">
              @if (busy()) { <span class="spinner" aria-hidden="true"></span> Pokretanje… }
              @else { Nastavi na plaćanje }
            </button>
          </form>
        </section>
      </div>
    }
  `,
})
export class StartSessionPage implements OnInit {
  private readonly api = inject(ParkingApi);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly vehicles = signal<Vehicle[]>([]);
  protected readonly zones = signal<Zone[]>([]);

  protected readonly form = inject(NonNullableFormBuilder).group({
    vehicleId: ['', Validators.required],
    zoneId: ['', Validators.required],
    durationMinutes: [0, [Validators.required, Validators.min(1)]],
  });

  private readonly zoneIdValue = toSignal(this.form.controls.zoneId.valueChanges, { initialValue: '' });
  private readonly durationValue = toSignal(this.form.controls.durationMinutes.valueChanges, {
    initialValue: this.form.controls.durationMinutes.value,
  });

  protected readonly selectedZone = computed(() => this.zones().find((zone) => zone.id === this.zoneIdValue()) ?? null);
  protected readonly durationChoices = computed(() => {
    const zone = this.selectedZone();
    return zone ? durationOptions(zone.minDurationMinutes, zone.maxDurationMinutes) : [];
  });
  protected readonly pricePreview = computed(() => {
    const zone = this.selectedZone();
    const duration = this.durationValue();
    if (!zone || !duration || duration <= 0) return null;
    return Math.round((zone.pricePerHour * duration / 60) * 100) / 100;
  });

  ngOnInit(): void {
    this.api.vehicles().pipe(takeUntilDestroyed(this.destroyRef)).subscribe((vehicles) => this.vehicles.set(vehicles));
    this.api.zones().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.loading.set(false)))
      .subscribe((zones) => this.zones.set(zones));
    // Kad se promeni zona, trajanje mora ostati unutar njenih granica - automatski izaberi prvu pill opciju.
    this.form.controls.zoneId.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      const choices = this.durationChoices();
      if (choices.length > 0) {
        this.pickDuration(choices[0]);
      }
    });
  }

  protected pickDuration(minutes: number): void {
    this.form.controls.durationMinutes.setValue(minutes);
  }

  protected formatDuration(minutes: number): string {
    if (minutes < 60) return `${minutes} min`;
    const hours = Math.floor(minutes / 60);
    const rest = minutes % 60;
    return rest ? `${hours} h ${rest}` : `${hours} h`;
  }

  protected submit(): void {
    if (this.busy() || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.error.set('');
    const { vehicleId, zoneId, durationMinutes } = this.form.getRawValue();
    this.api.startSession({ vehicleId, zoneId, durationMinutes })
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.busy.set(false)))
      .subscribe({
        // Stvarna navigacija ka PSP-u (drugi origin) - ne Angular ruta.
        next: (response) => { window.location.href = response.checkoutUrl; },
        error: (error: unknown) => this.error.set(apiError(error)),
      });
  }
}
