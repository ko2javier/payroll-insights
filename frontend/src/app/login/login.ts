import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';

import { AuthService } from '../auth/auth.service';

@Component({
  selector: 'app-login',
  templateUrl: './login.html',
  styleUrl: './login.scss',
})
export class Login {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly error = signal('');
  protected readonly sending = signal(false);

  protected onSubmit(event: Event, username: string, password: string) {
    event.preventDefault();
    this.logIn(username.trim(), password);
  }

  // The read-only account is public: anyone with the link can look around
  protected tryDemo() {
    this.logIn('demo', 'demo');
  }

  // One message for both mistakes: saying which one was wrong would confirm that the username exists
  private logIn(username: string, password: string) {
    this.error.set('');
    this.sending.set(true);
    this.auth.login(username, password).subscribe({
      next: () => this.router.navigateByUrl('/'),
      error: () => {
        this.error.set('Wrong username or password.');
        this.sending.set(false);
      },
    });
  }
}
