import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../services/auth.service';
import { ToastService } from '../../services/toast.service';

@Component({
  selector: 'app-login-view',
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `
    <div class="cb-glass p-4 p-md-5">
      <div class="text-center mb-4">
        <div class="cb-logo-box mx-auto mb-3"><i class="bi bi-bank2"></i></div>
        <span class="cb-chip mb-2"><i class="bi bi-shield-lock"></i> JWT Bearer Ativo</span>
        <h1 class="h3 fw-extrabold mb-1">Ceará Bank</h1>
        <p class="text-secondary small mb-0">Contas, transferências SAGA e operações atômicas</p>
      </div>

      <form [formGroup]="form" (ngSubmit)="entrar()" novalidate>
        <div class="mb-3">
          <label class="form-label small text-secondary fw-semibold">Usuário</label>
          <div class="input-group">
            <span class="input-group-text cb-input-group-text"><i class="bi bi-person"></i></span>
            <input type="text" class="form-control cb-input" formControlName="username" placeholder="seu.usuario" />
          </div>
        </div>

        <div class="mb-4">
          <label class="form-label small text-secondary fw-semibold">Senha</label>
          <div class="input-group">
            <span class="input-group-text cb-input-group-text"><i class="bi bi-key"></i></span>
            <input type="password" class="form-control cb-input" formControlName="password" placeholder="••••••••" />
          </div>
        </div>

        <button type="submit" class="btn btn-cb w-100 py-2.5" [disabled]="loading() || form.invalid">
          @if (loading()) {
            <span class="spinner-border spinner-border-sm me-2"></span> Autenticando...
          } @else {
            <i class="bi bi-box-arrow-in-right me-2"></i> Entrar no Banco
          }
        </button>
      </form>
    </div>
  `
})
export class LoginViewComponent {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  readonly loading = signal(false);
  readonly form = this.fb.nonNullable.group({
    username: ['', Validators.required],
    password: ['', Validators.required]
  });

  entrar(): void {
    if (this.form.invalid) {
      this.toast.warning('Informe usuário e senha.');
      return;
    }
    this.loading.set(true);
    this.auth.login(this.form.getRawValue()).subscribe({
      next: () => {
        this.loading.set(false);
        this.toast.success(`Sessão iniciada para ${this.auth.username()}.`, 'Bem-vindo');
      },
      error: (err) => {
        this.loading.set(false);
        this.toast.error(err?.error?.message || 'Credenciais inválidas.', 'Falha no login');
      }
    });
  }
}