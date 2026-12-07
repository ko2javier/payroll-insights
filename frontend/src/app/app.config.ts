import { ApplicationConfig, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { routes } from './app.routes';
import { AuthService } from './auth/auth.service';
import { unauthorizedInterceptor } from './auth/unauthorized.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // CSRF: HttpClient sends the XSRF-TOKEN cookie back as an X-XSRF-TOKEN header on its own,
    // for same-origin calls that change data
    provideHttpClient(withFetch(), withInterceptors([unauthorizedInterceptor])),
    // Ask who is logged in before the first route opens, so the guards already know.
    // The answer also brings the CSRF cookie the login form needs.
    provideAppInitializer(() => firstValueFrom(inject(AuthService).refresh())),
  ]
};
