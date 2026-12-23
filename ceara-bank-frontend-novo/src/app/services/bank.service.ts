import { environment } from '../../environments/environment';
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import {
  ContaRequestDTO,
  ContaResponseDTO,
  MovimentacaoRequestDTO,
  OperacaoAtomica,
  SaldoResponseDTO,
  TransferenciaRequestDTO
} from '../models/bank.models';

@Injectable({ providedIn: 'root' })
export class BankService {
  private readonly http = inject(HttpClient);
  private readonly contasUrl = environment.apiUrls.contas;
  private readonly transferUrl = environment.apiUrls.transferencias;

  private headers(idempotencyKey: string, correlationId?: string): HttpHeaders {
    let h = new HttpHeaders({ 'Idempotency-Key': idempotencyKey });
    if (correlationId) h = h.set('X-Correlation-Id', correlationId);
    return h;
  }

  buscarMinhaConta() {
    return this.http.get<ContaResponseDTO>(`${this.contasUrl}/me`);
  }

  criarConta(dto: ContaRequestDTO, idempotencyKey: string) {
    return this.http.post<ContaResponseDTO>(this.contasUrl, dto, {
      headers: this.headers(idempotencyKey)
    });
  }

  consultarSaldo(username: string) {
    return this.http.get<SaldoResponseDTO>(`${this.contasUrl}/saldo/${encodeURIComponent(username)}`);
  }

  criarContaTeste(id: string, saldoInicial: number) {
    return this.http.post(`${this.contasUrl}/criarContaTeste`, null, {
      params: { id, saldoInicial: String(saldoInicial) },
      responseType: 'text'
    });
  }

  operacaoAtomica(tipo: OperacaoAtomica, dto: MovimentacaoRequestDTO, idempotencyKey: string, correlationId: string) {
    const path = tipo === 'DEBITO' ? 'debitar' : tipo === 'CREDITO' ? 'creditar' : 'estornar';
    return this.http.post<void>(`${this.contasUrl}/${path}`, dto, {
      headers: this.headers(idempotencyKey, correlationId)
    });
  }

  transferir(dto: TransferenciaRequestDTO, idempotencyKey: string, correlationId: string) {
    return this.http.post<void>(this.transferUrl, dto, {
      headers: this.headers(idempotencyKey, correlationId)
    });
  }
}