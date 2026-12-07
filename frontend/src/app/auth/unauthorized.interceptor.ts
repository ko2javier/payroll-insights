import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';

import { AuthService } from './auth.service';

// A 401 in the middle of the work means the session is gone (30 minutes idle, or a server restart):
// back to the login page. A 401 from the login itself is a wrong password, and "who am I" answers
// 401 to anyone not logged in: those two are for their callers to handle.
const OWN_ANSWER = ['/auth/login', '/auth/me'];

export const unauthorizedInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return next(request).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401 && !OWN_ANSWER.some((path) => request.url.endsWith(path))) {
        auth.forget();
        router.navigateByUrl('/login');
      }
      return throwError(() => error);
    }),
  );
};
