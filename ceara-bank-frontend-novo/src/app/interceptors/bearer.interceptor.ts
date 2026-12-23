import { environment } from '../../environments/environment';
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { ToastService } from '../services/toast.service';

const PROTECTED_HOSTS = ['localhost:8081', 'localhost:8082', 'localhost:8083'];

export const bearerInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const toast = inject(ToastService);

  const isLogin = req.url.includes('/api/v1/auth/login');
  const isBankApi = environment.protectedHosts.some((h) => req.url.includes(h));
  const token = auth.token();

  const request = !isLogin && isBankApi && token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(request).pipe(
    catchError((err: HttpErrorResponse) => {
      if (!isLogin && err.status === 401) {
        auth.logout();
        toast.warning('Sessão expirada ou token inválido. Faça login novamente.', '401 Unauthorized');
      } else if (!isLogin && err.status === 403) {
        toast.error('Acesso negado pelo filtro de segurança JWT.', '403 Forbidden');
      }
      return throwError(() => err);
    })
  );
};