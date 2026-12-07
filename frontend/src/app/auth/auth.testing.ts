// Test data only: a logged-in user for the component tests, served without HTTP.
import { computed, signal } from '@angular/core';
import { of } from 'rxjs';
import { vi } from 'vitest';

import { CurrentUser } from './auth.model';
import { AuthService } from './auth.service';

export const HR_MANAGER: CurrentUser = { username: 'hr-manager', role: 'HR_MANAGER' };
export const VIEWER: CurrentUser = { username: 'demo', role: 'VIEWER' };

export function fakeAuth(user: CurrentUser | null = HR_MANAGER) {
  const current = signal<CurrentUser | null | undefined>(user);
  return {
    user: current,
    canEdit: computed(() => current()?.role === 'HR_MANAGER'),
    login: vi.fn(),
    logout: vi.fn(() => {
      current.set(null);
      return of(undefined);
    }),
    forget: vi.fn(() => current.set(null)),
  };
}

export const provideTestAuth = (user: CurrentUser | null = HR_MANAGER) => ({
  provide: AuthService,
  useValue: fakeAuth(user),
});
