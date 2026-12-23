import { Component, OnInit, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../services/auth.service';
import { BankService } from '../../services/bank.service';
import { ToastService } from '../../services/toast.service';
import {
  ContaResponseDTO,
  OperacaoAtomica,
  SaldoResponseDTO,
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
        <button class="btn btn-outline-light btn-sm px-3" (click)="atualizarConta()">
          <i class="bi bi-arrow-clockwise me-1"></i> Atualizar saldo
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
              <div class="col-6"><span class="opacity-75 d-block">PIX</span><strong class="text-truncate d-block">{{ c.chavePix || '—' }}</strong></div>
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
              <li class="nav-item"><button class="nav-link" [class.active]="aba() === 'transferencia'" (click)="aba.set('transferencia')"><i class="bi bi-send-check me-1"></i> Transferência</button></li>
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
                    <span class="small text-secondary font-mono-cb">Idempotency-Key: {{ idempotencyConta().slice(0, 8) }}…</span>
                    <button class="btn btn-cb px-4" [disabled]="ocupado() || contaForm.invalid">
                      <i class="bi bi-plus-circle me-1"></i> Criar Conta
                    </button>
                  </div>
                </form>
              }

              @case ('transferencia') {
                <form [formGroup]="transfForm" (ngSubmit)="transferir()" novalidate>
                  <div class="row g-3">
                    <div class="col-md-6">
                      <label class="form-label small text-secondary">Conta origem *</label>
                      <input class="form-control cb-input font-mono-cb" formControlName="contaOrigem" placeholder="UUID ou username">
                    </div>
                    <div class="col-md-6">
                      <label class="form-label small text-secondary">Conta destino *</label>
                      <input class="form-control cb-input font-mono-cb" formControlName="contaDestino" placeholder="UUID ou username">
                    </div>
                    <div class="col-md-5">
                      <label class="form-label small text-secondary">Valor (R$) *</label>
                      <input type="number" step="0.01" min="0.01" class="form-control cb-input font-mono-cb" formControlName="valor">
                    </div>
                    <div class="col-md-7">
                      <label class="form-label small text-secondary">Descrição</label>
                      <input class="form-control cb-input" formControlName="descricao" placeholder="Transferência SAGA">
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
                <form [formGroup]="opForm" class="mb-4" novalidate>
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
                    <button type="button" class="btn btn-outline-warning" (click)="executarOp('DEBITO')">Debitar</button>
                    <button type="button" class="btn btn-cb" (click)="executarOp('CREDITO')">Creditar</button>
                    <button type="button" class="btn btn-outline-info" (click)="executarOp('ESTORNO')">Estornar</button>
                  </div>
                </form>

                <div class="row g-3">
                  <div class="col-md-6">
                    <div class="cb-meta">
                      <div class="small fw-bold mb-2">Consulta por username</div>
                      <div class="input-group input-group-sm">
                        <input class="form-control cb-input" [value]="buscaUser()" (input)="buscaUser.set($any($event.target).value)" placeholder="ex: aluno1">
                        <button class="btn btn-outline-light" type="button" (click)="consultarSaldo()">Buscar</button>
                      </div>
                      @if (saldoBusca(); as s) {
                        <div class="small mt-2">{{ s.nomeTitular }} — <strong class="font-mono-cb">{{ s.saldo | currency:'BRL':'symbol':'1.2-2':'pt-BR' }}</strong></div>
                      }
                    </div>
                  </div>
                  <div class="col-md-6">
                    <form [formGroup]="testeForm" (ngSubmit)="criarTeste()" class="cb-meta">
                      <div class="small fw-bold mb-2">Conta teste (sandbox)</div>
                      <div class="d-flex gap-2">
                        <input class="form-control form-control-sm cb-input font-mono-cb" formControlName="id" placeholder="id">
                        <input type="number" step="0.01" class="form-control form-control-sm cb-input font-mono-cb" formControlName="saldoInicial" placeholder="saldo">
                        <button class="btn btn-sm btn-outline-success">Criar</button>
                      </div>
                    </form>
                  </div>
                </div>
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
export class DashboardViewComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly bank = inject(BankService);
  private readonly toast = inject(ToastService);
  readonly auth = inject(AuthService);

  readonly tiposConta: TipoConta[] = ['CORRENTE', 'POUPANCA', 'SALARIO'];
  readonly aba = signal<Aba>('conta');
  readonly conta = signal<ContaResponseDTO | null>(null);
  readonly ocupado = signal(false);
  readonly idempotencyConta = signal(this.uuid());
  readonly buscaUser = signal('');
  readonly saldoBusca = signal<SaldoResponseDTO | null>(null);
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
    contaOrigem: ['', Validators.required],
    contaDestino: ['', Validators.required],
    valor: [0, [Validators.required, Validators.min(0.01)]],
    descricao: ['']
  });

  readonly opForm = this.fb.nonNullable.group({
    contaOrigem: ['', Validators.required],
    valor: [0, [Validators.required, Validators.min(0.01)]]
  });

  readonly testeForm = this.fb.nonNullable.group({
    id: ['', Validators.required],
    saldoInicial: [100, [Validators.required, Validators.min(0)]]
  });

  ngOnInit(): void {
    this.atualizarConta();
  }

  atualizarConta(): void {
    this.bank.buscarMinhaConta().subscribe({
      next: (res) => {
        this.conta.set(res);
        if (!this.transfForm.controls.contaOrigem.value) {
          this.transfForm.controls.contaOrigem.setValue(res.contaId);
        }
        if (!this.opForm.controls.contaOrigem.value) {
          this.opForm.controls.contaOrigem.setValue(res.contaId);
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
    }, this.idempotencyConta()).subscribe({
      next: (res) => {
        this.ocupado.set(false);
        this.conta.set(res);
        this.idempotencyConta.set(this.uuid());
        this.registrarLog('CRIAR_CONTA', `${res.agencia}/${res.numeroConta}`, corr, true);
        this.toast.success(`Conta ${res.agencia}/${res.numeroConta} criada!`, 'Conta ativa');
      },
      error: (err) => {
        this.ocupado.set(false);
        this.registrarLog('CRIAR_CONTA', `HTTP ${err.status || 'ERR'}`, corr, false);
        this.toast.error(err.status === 409 ? 'CPF já possui conta.' : (err?.error?.message || 'Erro ao criar conta.'));
      }
    });
  }

  transferir(): void {
    if (this.transfForm.invalid) return;
    const raw = this.transfForm.getRawValue();
    const key = this.uuid();
    const corr = this.uuid();
    this.ocupado.set(true);

    this.bank.transferir({
      contaOrigem: raw.contaOrigem.trim(),
      contaDestino: raw.contaDestino.trim(),
      valor: Number(raw.valor),
      descricao: raw.descricao.trim() || null
    }, key, corr).subscribe({
      next: () => {
        this.ocupado.set(false);
        this.registrarLog('TRANSFERENCIA', `R$ ${Number(raw.valor).toFixed(2)} → ${raw.contaDestino}`, corr, true);
        this.toast.success('Transferência SAGA concluída!');
        this.atualizarConta();
      },
      error: (err) => {
        this.ocupado.set(false);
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

    this.bank.operacaoAtomica(tipo, { contaOrigem: raw.contaOrigem.trim(), valor: Number(raw.valor) }, key, corr).subscribe({
      next: () => {
        this.ocupado.set(false);
        this.registrarLog(tipo, `${raw.contaOrigem} · R$ ${Number(raw.valor).toFixed(2)}`, corr, true);
        this.toast.success(`${tipo} aplicado com sucesso.`);
        this.atualizarConta();
      },
      error: (err) => {
        this.ocupado.set(false);
        this.registrarLog(tipo, `HTTP ${err.status || 'ERR'}`, corr, false);
        this.toast.error(err?.error?.message || `Falha em ${tipo}.`);
      }
    });
  }

  consultarSaldo(): void {
    const u = this.buscaUser().trim();
    if (!u) return;
    this.bank.consultarSaldo(u).subscribe({
      next: (s) => this.saldoBusca.set(s),
      error: () => {
        this.saldoBusca.set(null);
        this.toast.warning(`Conta "${u}" não encontrada.`);
      }
    });
  }

  criarTeste(): void {
    if (this.testeForm.invalid) return;
    const { id, saldoInicial } = this.testeForm.getRawValue();
    this.bank.criarContaTeste(id.trim(), Number(saldoInicial)).subscribe({
      next: (msg) => {
        this.toast.success(msg || `Conta teste ${id} criada.`);
        this.atualizarConta();
      },
      error: (err) => this.toast.error(err?.error?.message || 'Erro ao criar conta teste.')
    });
  }

  sair(): void {
    this.auth.logout();
    this.conta.set(null);
    this.logs.set([]);
    this.toast.info('Sessão encerrada.');
  }

  private registrarLog(acao: string, detalhe: string, correlationId: string, ok: boolean): void {
    const hora = new Date().toLocaleTimeString('pt-BR', { hour12: false });
    this.logs.update((list) => [{ id: this.uuid(), hora, acao, detalhe, correlationId, ok }, ...list].slice(0, 25));
  }

  private uuid(): string {
    return globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`;
  }
}