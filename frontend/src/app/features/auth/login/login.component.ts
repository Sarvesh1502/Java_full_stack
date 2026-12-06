import { Component, DestroyRef, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { AuthService } from '../../../core/services/auth.service';

/** After this long, tell the user the free-tier backend may be waking up. */
const SLOW_HINT_MS = 6000;

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './login.component.html',
  styleUrl: '../auth-form.scss',
})
export class LoginComponent {
  private fb = inject(FormBuilder);
  private auth = inject(AuthService);
  private router = inject(Router);
  private destroyRef = inject(DestroyRef);

  saving = signal(false);
  slow = signal(false);
  error = signal<string | null>(null);

  form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.saving.set(true);
    this.slow.set(false);
    this.error.set(null);

    const slowTimer = setTimeout(() => this.slow.set(true), SLOW_HINT_MS);
    this.destroyRef.onDestroy(() => clearTimeout(slowTimer));

    const { email, password } = this.form.getRawValue();
    this.auth.login({ email: email.trim(), password }).pipe(
      // Always stop the spinner — success, error or timeout (see authInterceptor).
      finalize(() => {
        clearTimeout(slowTimer);
        this.saving.set(false);
        this.slow.set(false);
      })
    ).subscribe({
      next: (res) => {
        const home = res.role === 'TPO' ? '/dashboard' : res.role === 'COMPANY' ? '/opportunities' : '/jobs';
        this.router.navigate([home]).then((ok) => {
          if (!ok) {
            this.error.set('Logged in, but the next page could not be opened. Please use the menu.');
          }
        });
      },
      error: (err) => {
        if (err?.status === 401) {
          this.error.set('Invalid email or password.');
        } else {
          this.error.set(err?.error?.error || `Login failed (HTTP ${err?.status ?? 'error'}). Please try again.`);
        }
      },
    });
  }
}
