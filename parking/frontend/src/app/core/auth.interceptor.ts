import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

const PUBLIC_ROUTES = ['/api/auth/login', '/api/auth/register', '/api/zones'];

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const isPublicGet = request.url.startsWith('/api/sessions/by-order/');
  if (!request.url.startsWith('/api/') || PUBLIC_ROUTES.includes(request.url) || isPublicGet) {
    return next(request);
  }

  const auth = inject(AuthService);
  const token = auth.accessToken();
  const authorized = token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request;
  return next(authorized).pipe(catchError((error: unknown) => {
    if (token && error instanceof HttpErrorResponse && error.status === 401) {
      auth.expire(token);
    }
    return throwError(() => error);
  }));
};
