import { Component, inject } from '@angular/core';
import { AuthService } from './services/auth.service';
import { ToastStackComponent } from './components/toast-stack/toast-stack.component';
import { LoginViewComponent } from './components/login-view/login-view.component';
import { DashboardViewComponent } from './components/dashboard-view/dashboard-view.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [ToastStackComponent, LoginViewComponent, DashboardViewComponent],
  template: `
    <app-toast-stack />
    <main class="container py-4 py-md-5 min-vh-100 d-flex flex-column justify-content-center">
      @if (auth.isAuthenticated()) {
        <app-dashboard-view />
      } @else {
        <div class="row justify-content-center">
          <div class="col-md-6 col-lg-5">
            <app-login-view />
          </div>
        </div>
      }
    </main>
  `
})
export class AppComponent {
  readonly auth = inject(AuthService);
}