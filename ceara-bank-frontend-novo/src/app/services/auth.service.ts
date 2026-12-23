import { environment } from '../../environments/environment';
import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { tap } from 'rxjs';
import { LoginRequest, LoginResponse } from '../models/bank.models';

const TOKEN_KEY = 'cb_bearer_token';
const USER_KEY = 'cb_username';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly loginUrl = `${environment.apiUrls.seguranca}/login`;

  readonly token = signal<string | null>(localStorage.getItem(TOKEN_KEY));
  readonly username = signal<string | null>(localStorage.getItem(USER_KEY));

  isAuthenticated(): boolean {
    return Boolean(this.token());
  }

  login(payload: LoginRequest) {
    return this.http.post<LoginResponse>(this.loginUrl, payload).pipe(
      tap((res) => {
        const jwt = res.token ?? res.accessToken ?? '';
        const user = res.username ?? payload.username;
        localStorage.setItem(TOKEN_KEY, jwt);
        localStorage.setItem(USER_KEY, user);
        this.token.set(jwt);
        this.username.set(user);
      })
    );
  }

  logout(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    this.token.set(null);
    this.username.set(null);
  }
}