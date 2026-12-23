import { Injectable, signal } from '@angular/core';
import { ToastItem, ToastKind } from '../models/bank.models';

@Injectable({ providedIn: 'root' })
export class ToastService {
  private seq = 0;
  readonly items = signal<ToastItem[]>([]);

  push(kind: ToastKind, title: string, message: string, ttl = 4800): void {
    const id = ++this.seq;
    this.items.update((list) => [...list, { id, kind, title, message }]);
    setTimeout(() => this.dismiss(id), ttl);
  }

  success = (msg: string, title = 'Operação concluída') => this.push('success', title, msg);
  error = (msg: string, title = 'Falha na operação') => this.push('danger', title, msg, 6500);
  warning = (msg: string, title = 'Atenção') => this.push('warning', title, msg);
  info = (msg: string, title = 'Info') => this.push('info', title, msg);

  dismiss(id: number): void {
    this.items.update((list) => list.filter((t) => t.id !== id));
  }
}