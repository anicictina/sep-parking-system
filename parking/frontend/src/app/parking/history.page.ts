import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ParkingApi } from '../core/parking-api.service';
import { ParkingSessionSummary, SESSION_STATUS_LABELS } from '../core/parking.models';
import { apiError } from '../core/api-errors';

@Component({
  imports: [DatePipe],
  template: `
    <div class="page-heading">
      <div>
        <h1>Istorija parkiranja</h1>
        <p class="secondary">Pregled istorije parkiranja i izvršenih plaćanja.</p>
      </div>
    </div>

    @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }
    @if (loading()) {
      <p class="loading"><span class="spinner" aria-hidden="true"></span> Učitavanje…</p>
    } @else if (sessions().length === 0) {
      <p class="muted">Još uvek nemaš istoriju parkiranja.</p>
    } @else {
      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th scope="col">Datum</th>
              <th scope="col">Zona</th>
              <th scope="col">Vozilo</th>
              <th scope="col">Trajanje</th>
              <th scope="col" style="text-align:right">Iznos</th>
              <th scope="col">Status</th>
            </tr>
          </thead>
          <tbody>
            @for (session of sessions(); track session.id) {
              <tr>
                <td>{{ session.createdAt | date: 'dd.MM.yyyy' }}</td>
                <td>{{ session.zoneName }}</td>
                <td><span class="plate-tag" style="font-size:.78rem">{{ session.licensePlate }}</span></td>
                <td>
                  @if (session.startsAt) {
                    {{ session.startsAt | date: 'HH:mm' }}–{{ session.endsAt | date: 'HH:mm' }}
                  } @else {
                    <span class="muted">—</span>
                  }
                </td>
                <td style="text-align:right;font-weight:600">{{ session.amount }} {{ session.currency }}</td>
                <td>
                  <span class="badge" [class.badge-success]="session.status === 'ACTIVE'"
                        [class.badge-error]="session.status === 'PAYMENT_FAILED'"
                        [class.badge-neutral]="session.status !== 'ACTIVE' && session.status !== 'PAYMENT_FAILED'">
                    {{ statusLabel(session.status) }}
                  </span>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }
  `,
})
export class HistoryPage implements OnInit {
  private readonly api = inject(ParkingApi);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly sessions = signal<ParkingSessionSummary[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal('');

  ngOnInit(): void {
    this.api.history().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.loading.set(false)))
      .subscribe({
        next: (sessions) => this.sessions.set(sessions),
        error: (error: unknown) => this.error.set(apiError(error)),
      });
  }

  protected statusLabel(status: ParkingSessionSummary['status']): string {
    return SESSION_STATUS_LABELS[status];
  }
}
