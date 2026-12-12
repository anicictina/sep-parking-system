import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { interval, startWith, switchMap } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ParkingApi } from '../core/parking-api.service';
import { ParkingSessionSummary } from '../core/parking.models';
import { apiError } from '../core/api-errors';

const URGENT_THRESHOLD_MS = 5 * 60 * 1000;

function remaining(endsAt: string | null): { text: string; ms: number } {
  if (!endsAt) return { text: '—', ms: Infinity };
  const ms = new Date(endsAt).getTime() - Date.now();
  if (ms <= 0) return { text: 'Ističe…', ms: 0 };
  const totalSeconds = Math.floor(ms / 1000);
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;
  const pad = (value: number) => value.toString().padStart(2, '0');
  const text = hours > 0 ? `${hours}:${pad(minutes)}:${pad(seconds)}` : `${pad(minutes)}:${pad(seconds)}`;
  return { text, ms };
}

function progressPercent(startsAt: string | null, endsAt: string | null): number {
  if (!startsAt || !endsAt) return 0;
  const start = new Date(startsAt).getTime();
  const end = new Date(endsAt).getTime();
  const total = end - start;
  if (total <= 0) return 100;
  const elapsed = Date.now() - start;
  return Math.min(100, Math.max(0, Math.round((elapsed / total) * 100)));
}

@Component({
  imports: [RouterLink, DatePipe],
  template: `
    <div class="page-heading">
      <div>
        <h1>Aktivne sesije</h1>
        <p class="secondary">Pregled trenutno aktivnih parking sesija i vremena preostalog do isteka.</p>
      </div>
      <a class="btn btn-primary" routerLink="/app/start">Pokreni novi parking</a>
    </div>

    @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }
    @if (loading()) {
      <p class="loading"><span class="spinner" aria-hidden="true"></span> Učitavanje…</p>
    } @else if (sessions().length === 0) {
      <p class="muted">Trenutno nemaš aktivnih parking sesija.</p>
    } @else {
      <div class="card-grid">
        @for (session of sessions(); track session.id) {
          @let r = remainingFor(session);
          <article class="card session-card" [class.urgent]="r.ms < urgentThreshold">
            <div class="session-top">
              <div class="session-plate-group">
                <span class="muted" style="font-size:.85rem">{{ session.zoneName }}</span>
                <span class="plate-tag">{{ session.licensePlate }}</span>
              </div>
              <span class="badge" [class.badge-success]="r.ms >= urgentThreshold" [class.badge-pending]="r.ms < urgentThreshold">
                {{ r.ms < urgentThreshold ? 'Ističe uskoro' : 'Aktivna' }}
              </span>
            </div>
            <div class="stack" style="gap:.3rem">
              <span class="countdown num">{{ r.text }}</span>
              <span class="muted" style="font-size:.85rem">
                {{ session.startsAt | date: 'HH:mm' }} → {{ session.endsAt | date: 'HH:mm' }}
                · plaćeno {{ session.amount }} {{ session.currency }}
              </span>
            </div>
            <div class="progress-track"><div class="progress-fill" [style.width.%]="progressFor(session)"></div></div>
          </article>
        }
      </div>
    }
  `,
})
export class ActiveSessionsPage implements OnInit {
  private readonly api = inject(ParkingApi);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly sessions = signal<ParkingSessionSummary[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal('');
  protected readonly urgentThreshold = URGENT_THRESHOLD_MS;
  private readonly tick = signal(0);

  ngOnInit(): void {
    // Osvežava listu sa servera na svakih 15s (npr. istekla sesija nestaje iz aktivnih) i lokalno otkucava
    // sekunde između dva osvežavanja radi glatkog odbrojavanja.
    interval(15000).pipe(startWith(0), switchMap(() => this.api.activeSessions()), takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (sessions) => { this.sessions.set(sessions); this.loading.set(false); },
        error: (error: unknown) => { this.error.set(apiError(error)); this.loading.set(false); },
      });
    interval(1000).pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => this.tick.update((value) => value + 1));
  }

  protected remainingFor(session: ParkingSessionSummary) {
    this.tick(); // forsira ponovno racunanje svake sekunde
    return remaining(session.endsAt);
  }

  protected progressFor(session: ParkingSessionSummary): number {
    this.tick();
    return progressPercent(session.startsAt, session.endsAt);
  }
}
