import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from './auth.service';

// The app asks the server who is logged in before the first route opens (app.config.ts), so the
// answer is already there. Both guards only steer the screens: the server checks every request.

export const authGuard: CanActivateFn = () =>
  inject(AuthService).user() ? true : inject(Router).parseUrl('/login');

export const editorGuard: CanActivateFn = () =>
  inject(AuthService).canEdit() ? true : inject(Router).parseUrl('/');
