import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { AuthService } from '../../../core/services/auth.service';

/**
 * Public self-registration for STUDENTS only. Placement-officer (TPO) accounts
 * are created by the backend at startup or by an existing TPO.
 * If the placement cell already added a profile with the same email, the backend
 * links the new account to it automatically.
 */
@Component({
  selector: 'app-register',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './register.component.html',
  styleUrl: '../auth-form.scss',
})
export class RegisterComponent {
  private fb = inject(FormBuilder);
  private auth = inject(AuthService);
  private router = inject(Router);

  saving = signal(false);
  error = signal<string | null>(null);

  form = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(6), Validators.maxLength(100)]],
    confirmPassword: ['', Validators.required],
  });

  isInvalid(controlName: string): boolean {
    const control = this.form.get(controlName);
    return !!control && control.invalid && (control.dirty || control.touched);
  }

  passwordsMismatch(): boolean {
    const { password, confirmPassword } = this.form.getRawValue();
    return !!confirmPassword && password !== confirmPassword;
  }

  submit(): void {
    if (this.form.invalid || this.passwordsMismatch()) {
      this.form.markAllAsTouched();
      return;
    }

    this.saving.set(true);
    this.error.set(null);

    const raw = this.form.getRawValue();
    this.auth.register({
      email: raw.email.trim(),
      password: raw.password,
      role: 'STUDENT',
      name: raw.name.trim(),
    }).subscribe({
      next: () => this.router.navigate(['/jobs']),
      error: (err) => {
        const fieldErrors = err?.error?.fieldErrors as Record<string, string> | undefined;
        this.error.set(
          (fieldErrors && Object.values(fieldErrors).join(' ')) || err?.error?.error || 'Registration failed.'
        );
        this.saving.set(false);
      },
    });
  }
}
