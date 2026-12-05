import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { TimeoutError, catchError, throwError, timeout } from 'rxjs';

import { AuthService } from '../services/auth.service';
import { NotificationService } from '../services/notification.service';

/**
 * Upper limit for any API call. Generous on purpose: a sleeping Render free
 * instance can take about a minute to wake up, and that is not an error.
 */
export const API_TIMEOUT_MS = 90_000;

/**
 * Adds the JWT to every API call, and turns failures into readable messages:
 * - no response within API_TIMEOUT_MS  -> timeout message (status 0)
 * - network / CORS / DNS failure       -> "cannot reach the server" (status 0)
 * - 401 on a request that carried a token -> log out and go to the login page
 * Components read the message from `err.error.error`, like any backend error.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const notify = inject(NotificationService);
  const token = auth.getToken();

  const request = token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(request).pipe(
    timeout(API_TIMEOUT_MS),
    catchError((err: unknown) => {
      if (err instanceof TimeoutError) {
        return throwError(() => new HttpErrorResponse({
          status: 0,
          statusText: 'Timeout',
          url: req.url,
          error: {
            error: 'The server did not respond in time. It may still be starting up — please try again in a minute.',
          },
        }));
      }

      if (err instanceof HttpErrorResponse && err.status === 0) {
        return throwError(() => new HttpErrorResponse({
          status: 0,
          statusText: err.statusText,
          url: err.url ?? req.url,
          error: {
            error: 'Cannot reach the server. Check your internet connection and try again. '
              + 'If this keeps happening, the backend URL or its CORS setting is misconfigured.',
          },
        }));
      }

      if (token && err instanceof HttpErrorResponse && err.status === 401) {
        auth.logout();
        notify.error('Your session has expired. Please log in again.');
        router.navigate(['/login']);
      }
      return throwError(() => err);
    })
  );
};
