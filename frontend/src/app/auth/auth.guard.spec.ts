import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, RouterStateSnapshot, UrlTree } from '@angular/router';

import { CurrentUser } from './auth.model';
import { authGuard, editorGuard } from './auth.guard';
import { HR_MANAGER, provideTestAuth, VIEWER } from './auth.testing';

describe('auth guards', () => {
  function run(guard: typeof authGuard, user: CurrentUser | null) {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideTestAuth(user)] });
    const answer = TestBed.runInInjectionContext(() =>
      guard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot),
    );
    return answer instanceof UrlTree ? answer.toString() : answer;
  }

  it('sends whoever is not logged in to the login page', () => {
    expect(run(authGuard, null)).toBe('/login');
  });

  it('lets a logged-in user in', () => {
    expect(run(authGuard, VIEWER)).toBe(true);
  });

  it('sends a viewer back to the list from the add and edit pages', () => {
    expect(run(editorGuard, VIEWER)).toBe('/');
  });

  it('lets the HR manager add and edit', () => {
    expect(run(editorGuard, HR_MANAGER)).toBe(true);
  });
});
