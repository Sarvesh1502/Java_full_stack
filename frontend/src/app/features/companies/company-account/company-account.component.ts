import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { AuthService } from '../../../core/services/auth.service';
import { CompanyService } from '../../../core/services/company.service';
import { NotificationService } from '../../../core/services/notification.service';

/**
 * TPO only: creates a COMPANY login for one company, so its recruiters can
 * publish and manage their own job opportunity posts. The TPO stays logged in.
 */
@Component({
  selector: 'app-company-account',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './company-account.component.html',
  styleUrl: './company-account.component.scss',
})
export class CompanyAccountComponent implements OnInit {
  private fb = inject(FormBuilder);
  private auth = inject(AuthService);
  private companyService = inject(CompanyService);
  private notify = inject(NotificationService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  companyId = 0;
  companyName = signal<string | null>(null);
  saving = signal(false);
  error = signal<string | null>(null);

  form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
    confirmPassword: ['', Validators.required],
  });

  ngOnInit(): void {
    this.companyId = Number(this.route.snapshot.paramMap.get('id'));
    this.companyService.getById(this.companyId).subscribe({
      next: (c) => this.companyName.set(c.name),
      error: () => this.error.set('Company not found.'),
    });
  }

  isInvalid(name: string): boolean {
    const c = this.form.get(name);
    return !!c && c.invalid && (c.dirty || c.touched);
  }

  mismatch(): boolean {
    const { password, confirmPassword } = this.form.getRawValue();
    return !!confirmPassword && password !== confirmPassword;
  }

  submit(): void {
    if (this.form.invalid || this.mismatch()) {
      this.form.markAllAsTouched();
      return;
    }
    const { email, password } = this.form.getRawValue();
    this.saving.set(true);
    this.error.set(null);

    this.auth.createAccount({ email: email.trim(), password, role: 'COMPANY', companyId: this.companyId }).subscribe({
      next: (res) => {
        this.notify.success(`Company login ${res.email} created. Share the password securely with the recruiter.`);
        this.router.navigate(['/companies']);
      },
      error: (err) => {
        const fieldErrors = err?.error?.fieldErrors as Record<string, string> | undefined;
        this.error.set((fieldErrors && Object.values(fieldErrors).join(' ')) || err?.error?.error || 'Could not create the account.');
        this.saving.set(false);
      },
    });
  }
}
