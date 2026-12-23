import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { AuthService } from '../../services/auth.service';
import { BankService } from '../../services/bank.service';
import { ToastService } from '../../services/toast.service';
import {
  ContaResponseDTO,
  OperacaoAtomica,
  SessaoLogItem,
  TipoConta
} from '../../models/bank.models';

type Aba = 'conta' | 'transferencia' | 'operacoes' | 'auditoria';

@Component({
  selector: 'app-dashboard-view',
  standalone: true,
  imports: [ReactiveFormsModule, CurrencyPipe],
  template: `
    <!-- Topbar -->
    <header class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
      <div class="d-flex align-items-center gap-3">
        <div class="cb-logo-box"><i class="bi bi-bank2"></i></div>
        <div>
          <div class="d-flex align-items-center gap-2">
            <h1 class="h4 fw-bold mb-0">Ceará Bank</h1>
            <span class="cb-chip"><i class="bi bi-lock-fill"></i> Bearer OK</span>
          </div>
          <small class="text-secondary">Operador: <strong class="text-light">{{ auth.username() }}</strong></small>
        </div>
      </div>

      <div class="d-flex gap-2">
        <button class="btn btn-outline-light btn-sm px-3" (click)="atualizarConta()" [disabled]="atualizandoSaldo()">
          <i class="bi bi-arrow-clockwise me-1" [class.spin]="atualizandoSaldo()"></i> Atualizar saldo
        </button>
        <button class="btn btn-outline-danger btn-sm px-3" (click)="sair()">
          <i class="bi bi-box-arrow-right me-1"></i> Sair
        </button>
      </div>
    </header>

    <!-- Hero Saldo + Navegação -->
    <div class="row g-4 mb-4">
      <div class="col-lg-5">
        <div class="cb-hero-card h-100">
          <div class="d-flex justify-content-between align-items-start mb-3">
            <div>
              <div class="small text-uppercase opacity-75">Saldo disponível</div>
              <div class="cb-saldo tabular font-mono-cb">
                {{ (conta()?.saldo ?? 0) | currency:'BRL':'symbol':'1.2-2':'pt-BR' }}
              </div>
            </div>
            <i class="bi bi-wallet2 fs-2 opacity-75"></i>
          </div>

          @if (conta(); as c) {
            <div class="cb-meta row g-2 small">
              <div class="col-6"><span class="opacity-75 d-block">Agência</span><strong class="font-mono-cb">{{ c.agencia }}</strong></div>
              <div class="col-6"><span class="opacity-75 d-block">Conta</span><strong class="font-mono-cb">{{ c.numeroConta }}</strong></div>
              <div class="col-6"><span class="opacity-75 d-block">Tipo</span><strong>{{ c.tipoConta }}</strong></div>
              <div class="col-6"><span class="opacity-75 d-block">PIX</span><strong class="text-truncate d-block">{{ pixDaConta(c) || '-' }}</strong></div>
              <div class="col-12"><span class="opacity-75 d-block">Titular</span><strong>{{ c.nomeTitular }}</strong></div>
            </div>
          } @else {
            <div class="cb-meta small opacity-75">
              Nenhuma conta vinculada ao seu usuário ainda. Abra na aba <strong>Conta & Cadastro</strong>.
            </div>
          }
        </div>
      </div>

      <div class="col-lg-7">
        <div class="cb-glass p-4 h-100 d-flex flex-column justify-content-between">
          <div>
            <ul class="nav nav-pills cb-tabs gap-2 mb-4">
              <li class="nav-item"><button class="nav-link" [class.active]="aba() === 'conta'" (click)="aba.set('conta')"><i class="bi bi-person-vcard me-1"></i> Conta & Cadastro</button></li>
              <li class="nav-item"><button class="nav-link" [class.active]="aba() === 'transferencia'" (click)="aba.set('transferencia')"><i class="bi bi-send-check me-1"></i> Transferência PIX</button></li>
              <li class="nav-item"><button class="nav-link" [class.active]="aba() === 'operacoes'" (click)="aba.set('operacoes')"><i class="bi bi-cpu me-1"></i> Operações & Teste</button></li>
              <li class="nav-item"><button class="nav-link" [class.active]="aba() === 'auditoria'" (click)="aba.set('auditoria')"><i class="bi bi-journal-code me-1"></i> Rastro ({{ logs().length }})</button></li>
            </ul>

            @switch (aba()) {
              @case ('conta') {
                <form [formGroup]="contaForm" (ngSubmit)="criarConta()" novalidate>
                  <div class="row g-3">
                    <div class="col-md-7">
                      <label class="form-label small text-secondary">Nome completo *</label>
                      <input class="form-control cb-input" formControlName="nomeCompleto" placeholder="Titular da conta">
                    </div>
                    <div class="col-md-5">
                      <label class="form-label small text-secondary">CPF *</label>
                      <input class="form-control cb-input font-mono-cb" formControlName="cpf" placeholder="000.000.000-00">
                    </div>
                    <div class="col-md-4">
                      <label class="form-label small text-secondary">Tipo *</label>
                      <select class="form-select cb-input" formControlName="tipoConta">
                        @for (t of tiposConta; track t) { <option [value]="t">{{ t }}</option> }
                      </select>
                    </div>
                    <div class="col-md-4">
                      <label class="form-label small text-secondary">E-mail</label>
                      <input type="email" class="form-control cb-input" formControlName="email" placeholder="cliente@email.com">
                    </div>
                    <div class="col-md-4">
                      <label class="form-label small text-secondary">Telefone</label>
                      <input class="form-control cb-input" formControlName="telefone" placeholder="(85) 99999-9999">
                    </div>
                    <div class="col-12">
                      <label class="form-label small text-secondary">Chave PIX</label>
                      <input class="form-control cb-input" formControlName="chavePix" placeholder="CPF, e-mail, celular ou EVP">
                    </div>
                  </div>
                  <div class="d-flex justify-content-between align-items-center mt-4">
                    <span class="small text-secondary font-mono-cb">Idempotency-Key: {{ idempotencyConta().slice(0, 8) }}...</span>
                    <button class="btn btn-cb px-4" [disabled]="ocupado() || contaForm.invalid">
                      <i class="bi bi-plus-circle me-1"></i> Criar Conta
                    </button>
                  </div>
                </form>
              }

              @case ('transferencia') {
                <form [formGroup]="transfForm" (ngSubmit)="transferir()" novalidate>
                  <div class="row g-3">
                    <div class="col-12">
                      <label class="form-label small text-secondary">Chave PIX destino *</label>
                      <input class="form-control cb-input font-mono-cb" formControlName="contaDestino" placeholder="ex: abreujr@gmail.com">
                    </div>
                    <div class="col-md-5">
                      <label class="form-label small text-secondary">Valor (R$) *</label>
                      <input type="number" step="0.01" min="0.01" class="form-control cb-input font-mono-cb" formControlName="valor">
                    </div>
                    <div class="col-md-7">
                      <label class="form-label small text-secondary">Descrição</label>
                      <input class="form-control cb-input" formControlName="descricao" placeholder="Transferência PIX">
                    </div>
                  </div>
                  <div class="d-flex justify-content-end mt-4">
                    <button class="btn btn-cb px-4" [disabled]="ocupado() || transfForm.invalid">
                      <i class="bi bi-send-check me-1"></i> Executar Transferência
                    </button>
                  </div>
                </form>
              }

              @case ('operacoes') {
                <form [formGroup]="opForm" novalidate>
                  <div class="row g-3">
                    <div class="col-md-7">
                      <label class="form-label small text-secondary">Conta / ID *</label>
                      <input class="form-control cb-input font-mono-cb" formControlName="contaOrigem">
                    </div>
                    <div class="col-md-5">
                      <label class="form-label small text-secondary">Valor (R$) *</label>
                      <input type="number" step="0.01" min="0.01" class="form-control cb-input font-mono-cb" formControlName="valor">
                    </div>
                  </div>
                  <div class="d-flex flex-wrap gap-2 mt-3">
                    <button type="button" class="btn btn-outline-warning" [disabled]="ocupado()" (click)="executarOp('DEBITO')">Debitar</button>
                    <button type="button" class="btn btn-cb" [disabled]="ocupado()" (click)="executarOp('CREDITO')">Creditar</button>
                    <button type="button" class="btn btn-outline-info" [disabled]="ocupado()" (click)="executarOp('ESTORNO')">Estornar</button>
                  </div>
                </form>
              }

              @case ('auditoria') {
                @if (logs().length === 0) {
                  <p class="text-secondary small mb-0">Nenhuma operação registrada nesta sessão ainda.</p>
                } @else {
                  <div class="d-flex flex-column gap-2" style="max-height: 290px; overflow: auto;">
                    @for (l of logs(); track l.id) {
                      <div class="cb-log-row d-flex justify-content-between align-items-center small">
                        <div>
                          <span class="badge me-2" [class.bg-success]="l.ok" [class.bg-danger]="!l.ok">{{ l.acao }}</span>
                          <span>{{ l.detalhe }}</span>
                          <div class="text-secondary font-mono-cb" style="font-size: 0.72rem;">corr: {{ l.correlationId }}</div>
                        </div>
                        <span class="text-secondary font-mono-cb">{{ l.hora }}</span>
                      </div>
                    }
                  </div>
                }
              }
            }
          </div>
        </div>
      </div>
    </div>
  `
})
export class DashboardViewComponent implements OnInit, OnDestroy {
  private readonly fb = inject(FormBuilder);
  private readonly bank = inject(BankService);
  private readonly toast = inject(ToastService);
  readonly auth = inject(AuthService);

  private refreshTimer: ReturnType<typeof setTimeout> | null = null;

  readonly tiposConta: TipoConta[] = ['CORRENTE', 'POUPANCA', 'SALARIO'];
  readonly aba = signal<Aba>('conta');
  readonly conta = signal<ContaResponseDTO | null>(null);
  readonly ocupado = signal(false);
  readonly atualizandoSaldo = signal(false);
  readonly idempotencyConta = signal(this.uuid());
  readonly logs = signal<SessaoLogItem[]>([]);

  readonly contaForm = this.fb.nonNullable.group({
    nomeCompleto: ['', [Validators.required, Validators.minLength(3)]],
    cpf: ['', [Validators.required, Validators.minLength(11)]],
    tipoConta: ['CORRENTE' as TipoConta, Validators.required],
    email: [''],
    telefone: [''],
    chavePix: ['']
  });

  readonly transfForm = this.fb.nonNullable.group({
    contaDestino: ['', Validators.required],
    valor: [0, [Validators.required, Validators.min(0.01)]],
    descricao: ['']
  });

  readonly opForm = this.fb.nonNullable.group({
    contaOrigem: ['', Validators.required],
    valor: [0, [Validators.required, Validators.min(0.01)]]
  });

  ngOnInit(): void {
    this.atualizarConta();
  }

  ngOnDestroy(): void {
    this.limparRefreshTimer();
  }

  atualizarConta(): void {
    this.atualizandoSaldo.set(true);
    this.bank.buscarMinhaConta()
      .pipe(finalize(() => this.atualizandoSaldo.set(false)))
      .subscribe({
        next: (res) => {
          this.conta.set(res);
          const contaRef = this.resolverContaId(res);
          if (!this.opForm.controls.contaOrigem.value && contaRef) {
            this.opForm.controls.contaOrigem.setValue(contaRef);
          }
        },
        error: (err) => {
          if (err.status !== 404) this.toast.error('Erro ao consultar /contas/me.');
        }
      });
  }

  criarConta(): void {
    if (this.contaForm.invalid) return;
    const raw = this.contaForm.getRawValue();
    const corr = this.uuid();
    this.ocupado.set(true);

    this.bank.criarConta({
      nomeCompleto: raw.nomeCompleto.trim(),
      cpf: raw.cpf.replace(/\D/g, ''),
      tipoConta: raw.tipoConta,
      email: raw.email.trim() || null,
      telefone: raw.telefone.replace(/\D/g, '') || null,
      chavePix: raw.chavePix.trim() || null
    }, this.idempotencyConta())
      .pipe(finalize(() => this.ocupado.set(false)))
      .subscribe({
        next: (res) => {
          this.conta.set(res);
          this.idempotencyConta.set(this.uuid());
          this.registrarLog('CRIAR_CONTA', `${res.agencia}/${res.numeroConta}`, corr, true);
          this.toast.success(`Conta ${res.agencia}/${res.numeroConta} criada!`, 'Conta ativa');
        },
        error: (err) => {
          this.registrarLog('CRIAR_CONTA', `HTTP ${err.status || 'ERR'}`, corr, false);
          this.toast.error(err.status === 409 ? 'CPF já possui conta.' : (err?.error?.message || 'Erro ao criar conta.'));
        }
      });
  }

  transferir(): void {
    if (this.transfForm.invalid) return;
    const minhaConta = this.conta();
    const pixOrigem = this.pixDaConta(minhaConta);
    if (!pixOrigem) {
      this.toast.warning('Sua conta não tem chave PIX cadastrada.');
      return;
    }

    const raw = this.transfForm.getRawValue();
    const destino = raw.contaDestino.trim();
    const key = this.uuid();
    const corr = this.uuid();
    this.ocupado.set(true);

    this.bank.transferir({
      contaOrigem: pixOrigem,
      chavePixOrigem: pixOrigem,
      pixRemetente: pixOrigem,
      contaDestino: destino,
      contaDestinatario: destino,
      chavePixDestino: destino,
      tipo: 'PIX',
      valor: Number(raw.valor),
      descricao: raw.descricao.trim() || null
    } as any, key, corr)
      .pipe(finalize(() => this.ocupado.set(false)))
      .subscribe({
        next: () => {
          this.registrarLog('TRANSFERENCIA', `R$ ${Number(raw.valor).toFixed(2)} -> ${destino}`, corr, true);
          this.toast.success('Transferência PIX concluída!');
          this.agendarReloadAjaxSaldo();
        },
        error: (err) => {
          this.registrarLog('TRANSFERENCIA', `HTTP ${err.status || 'ERR'}`, corr, false);
          this.toast.error(err?.error?.message || 'Falha na transferência.');
        }
      });
  }

  executarOp(tipo: OperacaoAtomica): void {
    if (this.opForm.invalid) return;
    const raw = this.opForm.getRawValue();
    const key = this.uuid();
    const corr = this.uuid();
    this.ocupado.set(true);

    this.bank.operacaoAtomica(tipo, { contaOrigem: raw.contaOrigem.trim(), valor: Number(raw.valor) }, key, corr)
      .pipe(finalize(() => this.ocupado.set(false)))
      .subscribe({
        next: () => {
          this.registrarLog(tipo, `${raw.contaOrigem} · R$ ${Number(raw.valor).toFixed(2)}`, corr, true);
          this.toast.success(`${tipo} aplicado com sucesso.`);
          this.agendarReloadAjaxSaldo();
        },
        error: (err) => {
          this.registrarLog(tipo, `HTTP ${err.status || 'ERR'}`, corr, false);
          this.toast.error(err?.error?.message || `Falha em ${tipo}.`);
        }
      });
  }

  sair(): void {
    this.limparRefreshTimer();
    this.auth.logout();
    this.conta.set(null);
    this.logs.set([]);
    this.toast.info('Sessão encerrada.');
  }

  pixDaConta(c: ContaResponseDTO | null): string {
    if (!c) return '';
    const raw = c as ContaResponseDTO & { chavePix?: string; contaPix?: string; pix?: string };
    return (raw.chavePix || raw.contaPix || raw.pix || '').toString().trim();
  }

  private agendarReloadAjaxSaldo(): void {
    this.atualizarConta();
    this.limparRefreshTimer();
    this.refreshTimer = setTimeout(() => this.atualizarConta(), 600);
  }

  private limparRefreshTimer(): void {
    if (this.refreshTimer) {
      clearTimeout(this.refreshTimer);
      this.refreshTimer = null;
    }
  }

  private resolverContaId(c: ContaResponseDTO | null): string {
    if (!c) return '';
    const raw = c as ContaResponseDTO & { id?: string; contaId?: string };
    return (raw.contaId || raw.id || c.numeroConta || '').toString().trim();
  }

  private registrarLog(acao: string, detalhe: string, correlationId: string, ok: boolean): void {
    const hora = new Date().toLocaleTimeString('pt-BR', { hour12: false });
    this.logs.update((list) => [{ id: this.uuid(), hora, acao, detalhe, correlationId, ok }, ...list].slice(0, 25));
  }

  private uuid(): string {
    return globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`;
  }
}