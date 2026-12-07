import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { vi } from 'vitest';

import { AuthService } from './auth.service';
import { provideTestAuth, VIEWER } from './auth.testing';
import { unauthorizedInterceptor } from './unauthorized.interceptor';

describe('unauthorizedInterceptor', () => {
  let http: HttpClient;
  let server: HttpTestingController;
  let navigate: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideTestAuth(VIEWER),
        provideHttpClient(withInterceptors([unauthorizedInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    server = TestBed.inject(HttpTestingController);
    navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
  });

  it('sends the user to the login page when the session has expired', () => {
    // When: the server no longer knows the session
    http.get('/api/employees').subscribe({ error: () => undefined });
    server.expectOne('/api/employees').flush(null, { status: 401, statusText: 'Unauthorized' });

    // Then
    expect(TestBed.inject(AuthService).user()).toBeNull();
    expect(navigate).toHaveBeenCalledWith('/login');
  });

  it('leaves a failed login to the login page itself', () => {
    // When: a wrong password is a 401 too
    http.post('/api/auth/login', null).subscribe({ error: () => undefined });
    server.expectOne('/api/auth/login').flush(null, { status: 401, statusText: 'Unauthorized' });

    // Then
    expect(navigate).not.toHaveBeenCalled();
  });

  it('lets any other error through untouched', () => {
    // When
    let status = 0;
    http.get('/api/employees/99').subscribe({ error: (error) => (status = error.status) });
    server.expectOne('/api/employees/99').flush(null, { status: 404, statusText: 'Not Found' });

    // Then
    expect(status).toBe(404);
    expect(navigate).not.toHaveBeenCalled();
  });
});
