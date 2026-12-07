import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { catchError, map, Observable, of, switchMap, tap, throwError } from 'rxjs';

import { environment } from '../../environments/environment';
import { CurrentUser } from './auth.model';

// The session lives in an HttpOnly cookie that this code never sees (docs/decisions/0007): the app
// only asks the server who is logged in. The CSRF token travels on its own: Angular reads the
// XSRF-TOKEN cookie and sends it back in a header on every change.
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/auth`;

  // undefined until the server answers; null when nobody is logged in
  readonly user = signal<CurrentUser | null | undefined>(undefined);
  // Only hides what a viewer can't do; the server refuses it anyway
  readonly canEdit = computed(() => this.user()?.role === 'HR_MANAGER');

  refresh(): Observable<CurrentUser | null> {
    return this.http.get<CurrentUser>(`${this.url}/me`).pipe(
      catchError((error: HttpErrorResponse) => (error.status === 401 ? of(null) : throwError(() => error))),
      tap((user) => this.user.set(user)),
    );
  }

  // A form post, the format Spring Security's login filter reads
  login(username: string, password: string): Observable<CurrentUser> {
    const form = new HttpParams().set('username', username).set('password', password);
    return this.http.post<CurrentUser>(`${this.url}/login`, form).pipe(tap((user) => this.user.set(user)));
  }

  // Logging out also clears the CSRF cookie, and the next request may well be a login, which needs
  // one: asking "who am I" again brings a fresh token (and a 401, since nobody is logged in now)
  logout(): Observable<void> {
    return this.http.post<void>(`${this.url}/logout`, null).pipe(
      tap(() => this.forget()),
      switchMap(() => this.refresh()),
      map(() => undefined),
    );
  }

  // The server no longer knows the session (it expired, or it restarted)
  forget() {
    this.user.set(null);
  }
}
