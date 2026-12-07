import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../environments/environment';
import { CurrentUser } from './auth.model';
import { AuthService } from './auth.service';
import { HR_MANAGER, VIEWER } from './auth.testing';

const API = environment.apiUrl;

describe('AuthService', () => {
  let service: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('knows nobody yet before the server answers', () => {
    // Then
    expect(service.user()).toBeUndefined();
  });

  it('asks the server who is logged in and remembers it', () => {
    // When
    service.refresh().subscribe();
    http.expectOne(`${API}/auth/me`).flush(VIEWER);

    // Then
    expect(service.user()).toEqual(VIEWER);
  });

  it('takes a 401 from the server as nobody logged in', () => {
    // When
    let answer: CurrentUser | null | undefined;
    service.refresh().subscribe((user) => (answer = user));
    http.expectOne(`${API}/auth/me`).flush(null, { status: 401, statusText: 'Unauthorized' });

    // Then
    expect(answer).toBeNull();
    expect(service.user()).toBeNull();
  });

  it('logs in with a form post, as Spring Security expects, and remembers the user', () => {
    // When
    service.login('demo', 'demo').subscribe();
    const request = http.expectOne(`${API}/auth/login`);
    request.flush(VIEWER);

    // Then
    expect(request.request.method).toBe('POST');
    expect(request.request.body.toString()).toBe('username=demo&password=demo');
    expect(service.user()).toEqual(VIEWER);
  });

  it('logs out and forgets the user', () => {
    // Given
    service.login('demo', 'demo').subscribe();
    http.expectOne(`${API}/auth/login`).flush(VIEWER);

    // When
    service.logout().subscribe();
    const request = http.expectOne(`${API}/auth/logout`);
    request.flush(null, { status: 204, statusText: 'No Content' });
    http.expectOne(`${API}/auth/me`).flush(null, { status: 401, statusText: 'Unauthorized' });

    // Then
    expect(request.request.method).toBe('POST');
    expect(service.user()).toBeNull();
  });

  it('asks for a new CSRF token after logging out, so the next login is not refused', () => {
    // Given: logging out also clears the CSRF cookie on the server's side
    service.logout().subscribe();
    http.expectOne(`${API}/auth/logout`).flush(null, { status: 204, statusText: 'No Content' });

    // When / Then: "who am I" answers 401 and brings a fresh token for the login form
    http.expectOne(`${API}/auth/me`).flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(service.user()).toBeNull();
  });

  it('lets only the HR manager edit', () => {
    // When
    service.login('demo', 'demo').subscribe();
    http.expectOne(`${API}/auth/login`).flush(VIEWER);
    const viewerCanEdit = service.canEdit();
    service.login('hr-manager', 'secret').subscribe();
    http.expectOne(`${API}/auth/login`).flush(HR_MANAGER);

    // Then
    expect(viewerCanEdit).toBe(false);
    expect(service.canEdit()).toBe(true);
  });
});
