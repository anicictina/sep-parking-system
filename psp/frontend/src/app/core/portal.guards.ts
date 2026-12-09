import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService, portalHome } from './auth.service';
import { PortalRole } from './portal.models';

export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return !!auth.accessToken() || router.parseUrl('/login');
};

export const roleGuard = (role: PortalRole): CanActivateFn => () => {
  const user = inject(AuthService).user();
  return user?.role === role || inject(Router).parseUrl(user ? portalHome(user) : '/login');
};

export const passwordGuard: CanActivateFn = () => {
  const user = inject(AuthService).user();
  return !user?.mustChangePassword || inject(Router).parseUrl('/change-password');
};

export const temporaryPasswordGuard: CanActivateFn = () => {
  const user = inject(AuthService).user();
  return !!user?.mustChangePassword || inject(Router).parseUrl(user ? portalHome(user) : '/login');
};

export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const user = auth.accessToken() ? auth.user() : null;
  return !user || inject(Router).parseUrl(portalHome(user));
};
