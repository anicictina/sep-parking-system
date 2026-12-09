import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { filter, tap } from 'rxjs';
import { PortalUser, TokenResponse } from './portal.models';

export function portalHome(user: PortalUser): string {
  if (user.mustChangePassword) return '/change-password';
  return user.role === 'SUPER_ADMIN' ? '/admin/merchants' : '/merchant/profile';
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = signal<{ token: string; expiresAt: number; user: PortalUser } | null>(null);
  private timer?: ReturnType<typeof setTimeout>;

  readonly user = computed(() => this.session()?.user ?? null);
  readonly notice = signal('');

  login(email: string, password: string) {
    return this.http.post<TokenResponse>('/api/auth/login', { email, password })
      .pipe(tap((response) => this.accept(response)));
  }

  changePassword(currentPassword: string, newPassword: string) {
    const token = this.session()?.token;
    return this.http.post<TokenResponse>('/api/auth/change-password', { currentPassword, newPassword })
      .pipe(
        filter(() => !!token && this.session()?.token === token),
        tap((response) => {
          this.accept(response);
          this.notice.set('Lozinka je uspešno promenjena.');
        }),
      );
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

  private accept(response: TokenResponse): void {
    clearTimeout(this.timer);
    const lifetime = response.expiresIn * 1000;
    this.session.set({ token: response.accessToken, user: response.user, expiresAt: Date.now() + lifetime });
    this.notice.set('');
    this.timer = setTimeout(() => this.expire(response.accessToken), lifetime);
  }

  private endSession(notice: string): void {
    clearTimeout(this.timer);
    this.session.set(null);
    this.notice.set(notice);
    void this.router.navigateByUrl('/login', { replaceUrl: true });
  }
}
