import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { tap } from 'rxjs';
import { AppUser, TokenResponse } from './parking.models';

export const PARKING_HOME = '/app/start';

type Session = { token: string; expiresAt: number; user: AppUser };

const STORAGE_KEY = 'parking.session';

/** sessionStorage prezivi puno osvezavanje/redirect u istom tabu (npr. povratak sa PSP-a/banke posle
 * placanja), ali se brise kad se tab ili browser zatvori - manje trajno od localStorage, a resava tacno
 * problem koji memorija-samo pristup ima: gubljenje prijave posle spoljasnjeg redirect lanca. */
function readStoredSession(): Session | null {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Session;
    if (!parsed.token || !parsed.user || typeof parsed.expiresAt !== 'number' || Date.now() >= parsed.expiresAt) {
      sessionStorage.removeItem(STORAGE_KEY);
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

function writeStoredSession(session: Session | null): void {
  try {
    if (session) {
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(session));
    } else {
      sessionStorage.removeItem(STORAGE_KEY);
    }
  } catch {
    // Privatni mod ili blokirano skladiste - prijava i dalje radi, samo ne prezivi redirect/osvezavanje.
  }
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = signal<Session | null>(readStoredSession());
  private timer?: ReturnType<typeof setTimeout>;

  readonly user = computed(() => this.session()?.user ?? null);
  readonly notice = signal('');

  constructor() {
    const restored = this.session();
    if (restored) {
      this.scheduleExpiry(restored.token, restored.expiresAt - Date.now());
    }
  }

  register(email: string, password: string) {
    return this.http.post<TokenResponse>('/api/auth/register', { email, password })
      .pipe(tap((response) => this.accept(response)));
  }

  login(email: string, password: string) {
    return this.http.post<TokenResponse>('/api/auth/login', { email, password })
      .pipe(tap((response) => this.accept(response)));
  }

  accessToken(): string | null {
    const session = this.session();
    if (session && Date.now() >= session.expiresAt) {
      this.expire(session.token);
      return null;
    }
    return session?.token ?? null;
  }

  expire(token: string): void {
    if (this.session()?.token === token) {
      this.endSession('Sesija je istekla ili više nije važeća. Prijavite se ponovo.');
    }
  }

  logout(): void {
    this.endSession('');
  }

  /** Osvežava korisnika u memoriji posle izmene profila (npr. podsetnik pre isteka) bez ponovne prijave. */
  updateUser(user: AppUser): void {
    const session = this.session();
    if (session) {
      const updated = { ...session, user };
      this.session.set(updated);
      writeStoredSession(updated);
    }
  }

  private accept(response: TokenResponse): void {
    const lifetime = response.expiresIn * 1000;
    const session: Session = { token: response.accessToken, user: response.user, expiresAt: Date.now() + lifetime };
    this.session.set(session);
    writeStoredSession(session);
    this.notice.set('');
    this.scheduleExpiry(response.accessToken, lifetime);
  }

  private scheduleExpiry(token: string, delay: number): void {
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.expire(token), Math.max(0, delay));
  }

  private endSession(notice: string): void {
    clearTimeout(this.timer);
    this.session.set(null);
    writeStoredSession(null);
    this.notice.set(notice);
    void this.router.navigateByUrl('/login', { replaceUrl: true });
  }
}
