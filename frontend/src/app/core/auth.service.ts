import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { LoginResponse, User } from './models';

const TOKEN_KEY = 'fundtrack.token';
const USER_KEY = 'fundtrack.user';

function read(key: string): string | null {
  try {
    return localStorage.getItem(key);
  } catch {
    return null;
  }
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly tokenSignal = signal<string | null>(read(TOKEN_KEY));
  readonly user = signal<User | null>(this.loadUser());
  readonly isReviewer = computed(() => {
    const role = this.user()?.role;
    return role === 'APPROVER' || role === 'ADMIN';
  });

  token(): string | null {
    return this.tokenSignal();
  }

  login(username: string, password: string): Observable<LoginResponse> {
    return this.http.post<LoginResponse>('/api/auth/login', { username, password }).pipe(
      tap((res) => {
        this.tokenSignal.set(res.token);
        this.user.set(res.user);
        try {
          localStorage.setItem(TOKEN_KEY, res.token);
          localStorage.setItem(USER_KEY, JSON.stringify(res.user));
        } catch {
          /* storage unavailable: session lasts until the tab closes */
        }
      }),
    );
  }

  logout(): void {
    this.tokenSignal.set(null);
    this.user.set(null);
    try {
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(USER_KEY);
    } catch {
      /* ignore */
    }
    this.router.navigate(['/login']);
  }

  private loadUser(): User | null {
    const raw = read(USER_KEY);
    if (!raw || !read(TOKEN_KEY)) {
      return null;
    }
    try {
      return JSON.parse(raw) as User;
    } catch {
      return null;
    }
  }
}
