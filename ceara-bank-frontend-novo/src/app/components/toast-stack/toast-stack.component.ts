import { Component, inject } from '@angular/core';
import { NgClass } from '@angular/common';
import { ToastService } from '../../services/toast.service';

@Component({
  selector: 'app-toast-stack',
  standalone: true,
  imports: [NgClass],
  template: `
    <div class="toast-wrap" aria-live="polite">
      @for (t of toast.items(); track t.id) {
        <div class="cb-toast" [ngClass]="'cb-toast--' + t.kind">
          <i class="bi fs-5 mt-1"
             [class.bi-check-circle-fill]="t.kind === 'success'"
             [class.bi-x-octagon-fill]="t.kind === 'danger'"
             [class.bi-exclamation-triangle-fill]="t.kind === 'warning'"
             [class.bi-info-circle-fill]="t.kind === 'info'"></i>
          <div class="flex-grow-1 min-w-0">
            <div class="fw-bold small">{{ t.title }}</div>
            <div class="small text-light opacity-75">{{ t.message }}</div>
          </div>
          <button type="button" class="btn-close btn-close-white" (click)="toast.dismiss(t.id)"></button>
        </div>
      }
    </div>
  `,
  styles: [`
    .toast-wrap {
      position: fixed; top: 1.2rem; right: 1.2rem; z-index: 9999;
      display: flex; flex-direction: column; gap: 0.7rem;
      width: min(390px, calc(100vw - 2.4rem));
    }
    .cb-toast {
      display: flex; gap: 0.75rem; align-items: flex-start;
      padding: 0.9rem 1rem; border-radius: 16px; color: #f8fafc;
      background: rgba(15, 23, 42, 0.95); backdrop-filter: blur(12px);
      border: 1px solid rgba(255, 255, 255, 0.14);
      box-shadow: 0 18px 42px rgba(0, 0, 0, 0.45);
    }
    .cb-toast--success { border-left: 4px solid #10b981; }
    .cb-toast--danger  { border-left: 4px solid #ef4444; }
    .cb-toast--warning { border-left: 4px solid #f59e0b; }
    .cb-toast--info    { border-left: 4px solid #38bdf8; }
  `]
})
export class ToastStackComponent {
  readonly toast = inject(ToastService);
}