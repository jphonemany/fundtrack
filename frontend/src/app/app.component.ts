import { Component, inject, ChangeDetectionStrategy } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';

const ROLE_NAMES = { REQUESTER: 'Requester', APPROVER: 'Approver', ADMIN: 'Admin' } as const;

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `
    <div class="env-banner">Demo environment. All people, programs, and dollar amounts are made up.</div>
    @if (auth.user(); as user) {
      <header class="topbar">
        <div class="topbar-inner">
          <a class="brand" routerLink="/dashboard">FundTrack <small>FY2027</small></a>
          <nav>
            <a routerLink="/dashboard" routerLinkActive="active">Dashboard</a>
            <a routerLink="/requests" routerLinkActive="active">Requests</a>
          </nav>
          <div class="user">
            <span class="user-name"><strong>{{ user.fullName }}</strong> ({{ roleNames[user.role] }})</span>
            <button class="link-btn" (click)="auth.logout()">Sign out</button>
          </div>
        </div>
      </header>
      <main class="container">
        <router-outlet />
      </main>
    } @else {
      <router-outlet />
    }
  `,
})
export class AppComponent {
  readonly auth = inject(AuthService);
  readonly roleNames = ROLE_NAMES;
}
