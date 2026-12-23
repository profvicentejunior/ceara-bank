import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { tap } from 'rxjs';
import { environment } from '../../environments/environment';
import { LoginRequest, LoginResponse } from '../models/bank.models';

const TOKEN_KEY = 'cb_bearer_token';
const USER_KEY = 'cb_username';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly loginUrl = `${environment.apiUrls.seguranca}/login`;

  readonly token = signal<string | null>(this.lerTokenValido());
  readonly username = signal<string | null>(
    this.lerTokenValido() ? localStorage.getItem(USER_KEY) : null
  );

  isAuthenticated(): boolean {
    const t = this.token();
    if (!t || this.isTokenExpirado(t)) {
      if (t) this.logout();
      return false;
    }
    return true;
  }

  login(payload: LoginRequest) {
    return this.http.post(this.loginUrl, payload, { responseType: 'text' }).pipe(
      tap((jwt) => {
        const tokenLimpo = jwt.trim();
        localStorage.setItem(TOKEN_KEY, tokenLimpo);
        localStorage.setItem(USER_KEY, payload.username);
        this.token.set(tokenLimpo);
        this.username.set(payload.username);
      })
    );
  }

  logout(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    this.token.set(null);
    this.username.set(null);
  }

  private lerTokenValido(): string | null {
    const saved = localStorage.getItem(TOKEN_KEY);
    if (!saved || this.isTokenExpirado(saved)) {
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(USER_KEY);
      return null;
    }
    return saved;
  }

  private isTokenExpirado(jwt: string): boolean {
    try {
      const partes = jwt.split('.');
      if (partes.length !== 3) return true;
      const payload = JSON.parse(atob(partes[1].replace(/-/g, '+').replace(/_/g, '/')));
      if (!payload.exp) return false;
      return Date.now() >= payload.exp * 1000;
    } catch {
      return true;
    }
  }
}