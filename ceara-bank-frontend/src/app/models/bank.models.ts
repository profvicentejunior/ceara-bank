export type TipoConta = 'CORRENTE' | 'POUPANCA' | 'SALARIO';
export type OperacaoAtomica = 'DEBITO' | 'CREDITO' | 'ESTORNO';
export type TipoTransferencia = 'PIX' | 'TED' | 'DOC' | 'BOLETO';
export type StatusTransferencia =
  | 'PENDENTE'
  | 'AGENDADA'
  | 'CANCELADA'
  | 'COMPENSACAO_PENDENTE'
  | 'COMPENSANDO'
  | 'DEBITADA'
  | 'ESTORNADA'
  | 'FALHA'
  | 'SUCESSO';
export type ToastKind = 'success' | 'danger' | 'warning' | 'info';

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  token?: string;
  accessToken?: string;
  username?: string;
}

export interface ContaRequestDTO {
  nomeCompleto: string;
  cpf: string;
  tipoConta: TipoConta;
  email?: string | null;
  telefone?: string | null;
  chavePix?: string | null;
}

export interface ContaResponseDTO {
  contaId: string;
  agencia: string;
  numeroConta: string;
  saldo: number;
  nomeTitular: string;
  cpfTitular: string;
  tipoConta: TipoConta;
  email?: string | null;
  telefone?: string | null;
  chavePix?: string | null;
}

export interface MovimentacaoRequestDTO {
  contaOrigem: string;
  valor: number;
  descricao?: string | null;
}

export interface TransferenciaRequestDTO {
  contaOrigem: string;
  codigoBancoDestinatario: string;
  agenciaDestinatario: string;
  contaDestinatario: string;
  documentoDestinatario: string;
  tipo: TipoTransferencia;
  valor: number;
  descricao?: string | null;
  contaDestino?: string | null;
}

export interface TransferenciaResponseDTO {
  id: string;
  contaOrigem: string;
  contaDestinatario: string;
  codigoBancoDestinatario?: string;
  agenciaDestinatario?: string;
  documentoDestinatario?: string;
  tipo: TipoTransferencia;
  valor: number;
  status: StatusTransferencia;
  dataHora: string;
  correlationId?: string;
  descricao?: string | null;
}

export interface SaldoResponseDTO {
  saldo: number;
  nomeTitular: string;
}

export interface ToastItem {
  id: number;
  kind: ToastKind;
  title: string;
  message: string;
}

export interface SessaoLogItem {
  id: string;
  hora: string;
  acao: string;
  detalhe: string;
  correlationId: string;
  ok: boolean;
}