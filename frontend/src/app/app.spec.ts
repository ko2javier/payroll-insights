import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { vi } from 'vitest';

import { App } from './app';
import { CurrentUser } from './auth/auth.model';
import { AuthService } from './auth/auth.service';
import { fakeAuth, HR_MANAGER, VIEWER } from './auth/auth.testing';

describe('App', () => {
  let auth: ReturnType<typeof fakeAuth>;

  async function render(user: CurrentUser | null) {
    auth = fakeAuth(user);
    TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    });
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('should render title', async () => {
    // When
    const page = await render(HR_MANAGER);

    // Then
    expect(page.querySelector('h1')?.textContent).toContain('Payroll Insights');
    expect(page.querySelector('.logo')?.textContent?.trim()).toBe('PI');
  });

  it('shows who is logged in', async () => {
    // When
    const page = await render(VIEWER);

    // Then
    expect(page.querySelector('.user')?.textContent).toContain('demo');
    expect(page.querySelector('.user')?.textContent).toContain('Read only');
  });

  it('offers to add employees only to the HR manager', async () => {
    // When
    const hrManagerPage = await render(HR_MANAGER);
    const hrManagerSees = hrManagerPage.querySelector('a.new') !== null;
    TestBed.resetTestingModule();
    const viewerPage = await render(VIEWER);

    // Then
    expect(hrManagerSees).toBe(true);
    expect(viewerPage.querySelector('a.new')).toBeNull();
  });

  it('shows no navigation on the login page', async () => {
    // When
    const page = await render(null);

    // Then
    expect(page.querySelector('nav')).toBeNull();
    expect(page.querySelector('.user')).toBeNull();
  });

  it('logs out and goes back to the login page', async () => {
    // Given
    const page = await render(VIEWER);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    // When
    (page.querySelector('button[name=logout]') as HTMLButtonElement).click();

    // Then
    expect(auth.logout).toHaveBeenCalled();
    expect(navigate).toHaveBeenCalledWith('/login');
  });
});
