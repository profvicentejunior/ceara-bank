import { environment } from '../../environments/environment';
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import {
  ContaRequestDTO,
  ContaResponseDTO,
  MovimentacaoRequestDTO,
  OperacaoAtomica,
  SaldoResponseDTO,
  TipoTransferencia,
  TransferenciaRequestDTO,
  TransferenciaResponseDTO
} from '../models/bank.models';

export interface TransferenciaPayloadDTO {
  contaOrigem: string;
  contaDestinatario?: string | null;
  contaDestino?: string | null;
  codigoBancoDestinatario?: string | null;
  agenciaDestinatario?: string | null;
  documentoDestinatario?: string | null;
  tipo?: TipoTransferencia;
  valor: number;
  descricao?: string | null;
}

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
    return this.http.get<ContaResponseDTO>(`${this.contasUrl}/buscarMinhaConta`);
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

  operacaoAtomica(
    tipo: OperacaoAtomica,
    dto: MovimentacaoRequestDTO,
    idempotencyKey: string,
    correlationId: string
  ) {
    const path = tipo === 'DEBITO' ? 'debitar' : tipo === 'CREDITO' ? 'creditar' : 'estornar';
    return this.http.post<void>(`${this.contasUrl}/${path}`, dto, {
      headers: this.headers(idempotencyKey, correlationId)
    });
  }

  transferir(
    dto: TransferenciaRequestDTO | TransferenciaPayloadDTO,
    idempotencyKey: string,
    correlationId: string
  ) {
    const body = this.normalizarTransferencia(dto);
    return this.http.post<TransferenciaResponseDTO>(this.transferUrl, body, {
      headers: this.headers(idempotencyKey, correlationId)
    });
  }

  private normalizarTransferencia(
    dto: TransferenciaRequestDTO | TransferenciaPayloadDTO
  ): TransferenciaRequestDTO {
    const raw = dto as TransferenciaPayloadDTO;
    const contaDestinatario = (raw.contaDestinatario ?? raw.contaDestino ?? '').trim();

    return {
      ...(dto as TransferenciaRequestDTO),
      contaOrigem: raw.contaOrigem.trim(),
      contaDestinatario,
      codigoBancoDestinatario: (raw.codigoBancoDestinatario ?? '001').trim() || '001',
      agenciaDestinatario: (raw.agenciaDestinatario ?? '0001').trim() || '0001',
      documentoDestinatario: (raw.documentoDestinatario ?? '00000000000').trim() || '00000000000',
      tipo: raw.tipo ?? 'PIX',
      valor: Number(raw.valor),
      descricao: raw.descricao?.trim() || 'Transferência'
    };
  }
}