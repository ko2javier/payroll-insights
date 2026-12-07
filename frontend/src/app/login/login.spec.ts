import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { AuthService } from '../auth/auth.service';
import { fakeAuth, VIEWER } from '../auth/auth.testing';
import { Login } from './login';

describe('Login', () => {
  let fixture: ComponentFixture<Login>;
  let auth: ReturnType<typeof fakeAuth>;
  let navigate: ReturnType<typeof vi.spyOn>;

  function element<T extends HTMLElement>(selector: string): T {
    return fixture.nativeElement.querySelector(selector) as T;
  }

  function submit(username: string, password: string) {
    element<HTMLInputElement>('input[name=username]').value = username;
    element<HTMLInputElement>('input[name=password]').value = password;
    element<HTMLFormElement>('form').dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  beforeEach(async () => {
    auth = fakeAuth(null);
    TestBed.configureTestingModule({
      imports: [Login],
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    });
    navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    await fixture.whenStable();
  });

  it('tells visitors how to try the app', () => {
    // Then
    expect(fixture.nativeElement.textContent).toContain('demo / demo');
  });

  it('logs in and opens the employee list', () => {
    // Given
    auth.login.mockReturnValue(of(VIEWER));

    // When
    submit('demo', 'demo');

    // Then
    expect(auth.login).toHaveBeenCalledWith('demo', 'demo');
    expect(navigate).toHaveBeenCalledWith('/');
  });

  it('says so when the username or password is wrong, without saying which', () => {
    // Given
    auth.login.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 401 })));

    // When
    submit('demo', 'wrong');

    // Then
    expect(element('[role=alert]').textContent).toContain('Wrong username or password');
    expect(navigate).not.toHaveBeenCalled();
  });

  it('fills in the demo account with one click', () => {
    // Given
    auth.login.mockReturnValue(of(VIEWER));

    // When
    element<HTMLButtonElement>('button[name=demo]').click();
    fixture.detectChanges();

    // Then
    expect(auth.login).toHaveBeenCalledWith('demo', 'demo');
  });
});
