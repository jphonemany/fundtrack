import { Component, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { errorMessage } from '../core/api.service';

// Seeded by DemoDataSeeder on the backend. Same password for everyone.
const DEMO_PASSWORD = 'demo1234';
const DEMO_USERS = [
  { username: 'arivera', name: 'Alex Rivera', role: 'Requester' },
  { username: 'jpatel', name: 'Jordan Patel', role: 'Approver' },
  { username: 'admin', name: 'Taylor Brooks', role: 'Admin' },
];

@Component({
  selector: 'app-login',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `
    <div class="login-page">
      <div class="login-box">
        <div class="brand">FundTrack</div>
        <p>Funding requests and program budgets</p>

        <form (ngSubmit)="submit()" class="panel">
          <label>
            Username
            <input name="username" [(ngModel)]="username" autocomplete="username" required />
          </label>
          <label>
            Password
            <input name="password" type="password" [(ngModel)]="password" autocomplete="current-password" required />
          </label>
          @if (error()) {
            <div class="alert alert-error" role="alert">{{ error() }}</div>
          }
          <button class="btn btn-primary" type="submit" [disabled]="busy()">
            {{ busy() ? 'Signing in...' : 'Sign in' }}
          </button>
        </form>

        <div class="demo">
          Trying it out? Every demo account uses the password <code>{{ demoPassword }}</code>.
          <table>
            @for (u of demoUsers; track u.username) {
              <tr>
                <td>{{ u.name }} <span class="muted">· {{ u.role }}</span></td>
                <td><button type="button" class="link-btn" (click)="signInAs(u.username)">Sign in as {{ u.name }}</button></td>
              </tr>
            }
          </table>
        </div>
      </div>
    </div>
  `,
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly demoUsers = DEMO_USERS;
  readonly demoPassword = DEMO_PASSWORD;

  username = '';
  password = '';
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);

  signInAs(username: string): void {
    this.username = username;
    this.password = DEMO_PASSWORD;
    this.submit();
  }

  submit(): void {
    if (!this.username || !this.password) {
      this.error.set('Enter a username and password.');
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.auth.login(this.username, this.password).subscribe({
      next: () => this.router.navigate(['/dashboard']),
      error: (err) => {
        this.error.set(errorMessage(err));
        this.busy.set(false);
      },
    });
  }
}
