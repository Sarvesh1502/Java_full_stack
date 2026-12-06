import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { Company } from '../../../core/models/company.model';
import { EMPLOYMENT_TYPES, EmploymentType, OpportunityRequest } from '../../../core/models/opportunity.model';
import { AuthService } from '../../../core/services/auth.service';
import { CompanyService } from '../../../core/services/company.service';
import { NotificationService } from '../../../core/services/notification.service';
import { OpportunityService } from '../../../core/services/opportunity.service';
import { LoadingSpinnerComponent } from '../../../shared/components/loading-spinner/loading-spinner.component';

const URL_PATTERN = /^https?:\/\/\S+$/;

/** Rejects comma-separated lists with more than 20 entries or any entry over 50 chars. */
function skillsValidator(control: AbstractControl): ValidationErrors | null {
  const skills = splitSkills(control.value);
  if (skills.length > 20) return { tooMany: true };
  if (skills.some((s) => s.length > 50)) return { tooLong: true };
  return null;
}

function splitSkills(value: string | null | undefined): string[] {
  return (value || '').split(',').map((s) => s.trim()).filter(Boolean);
}

function todayIso(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

@Component({
  selector: 'app-opportunity-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, LoadingSpinnerComponent],
  templateUrl: './opportunity-form.component.html',
  styleUrl: './opportunity-form.component.scss',
})
export class OpportunityFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private opportunityService = inject(OpportunityService);
  private companyService = inject(CompanyService);
  private notify = inject(NotificationService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  auth = inject(AuthService);

  readonly employmentTypes = EMPLOYMENT_TYPES;
  readonly today = todayIso();

  postId: number | null = null;
  /** Deadline as loaded, so an existing (past) deadline can be kept when editing. */
  private originalDeadline: string | null = null;

  loading = signal(false);
  saving = signal(false);
  error = signal<string | null>(null);
  companies = signal<Company[]>([]);
  companyName = signal<string | null>(null);

  /** Company accounts always post for their own company — no picker. */
  pickCompany = computed(() => this.auth.isTpo());

  form = this.fb.group({
    companyId: [null as number | null],
    title: ['', [Validators.required, Validators.maxLength(150)]],
    employmentType: ['FULL_TIME' as EmploymentType, Validators.required],
    location: ['', [Validators.required, Validators.maxLength(100)]],
    ctcLpa: [null as number | null, [Validators.required, Validators.min(0), Validators.max(200)]],
    openings: [1 as number | null, [Validators.required, Validators.min(1), Validators.max(10000)]],
    applicationDeadline: ['', Validators.required],
    requiredSkills: ['', skillsValidator],
    description: ['', [Validators.required, Validators.maxLength(4000)]],
    externalApplyUrl: ['', [Validators.maxLength(500), Validators.pattern(URL_PATTERN)]],
  });

  ngOnInit(): void {
    if (this.pickCompany()) {
      this.form.controls.companyId.addValidators(Validators.required);
      this.form.controls.companyId.updateValueAndValidity();
      this.companyService.getAll().subscribe({
        next: (companies) => this.companies.set(companies),
        error: () => this.error.set('Could not load companies.'),
      });
    }

    const idParam = this.route.snapshot.paramMap.get('id');
    if (idParam) {
      this.postId = Number(idParam);
      this.loading.set(true);
      this.opportunityService.getById(this.postId).subscribe({
        next: (o) => {
          if (!o.canManage) {
            this.notify.error('You can only edit your own company\'s posts.');
            this.router.navigate(['/opportunities']);
            return;
          }
          this.originalDeadline = o.applicationDeadline ?? null;
          this.companyName.set(o.companyName);
          this.form.patchValue({
            companyId: o.companyId,
            title: o.title,
            employmentType: (o.employmentType || 'FULL_TIME') as EmploymentType,
            location: o.location ?? '',
            ctcLpa: o.ctcLpa ?? null,
            openings: o.openings ?? 1,
            applicationDeadline: o.applicationDeadline ?? '',
            requiredSkills: o.requiredSkills.join(', '),
            description: o.description ?? '',
            externalApplyUrl: o.externalApplyUrl ?? '',
          });
          this.loading.set(false);
        },
        error: (err) => {
          this.error.set(err?.error?.error || 'Could not load this post.');
          this.loading.set(false);
        },
      });
    }
  }

  isInvalid(name: string): boolean {
    const c = this.form.get(name);
    return !!c && c.invalid && (c.dirty || c.touched);
  }

  /** The deadline may not be in the past, except an unchanged deadline on an existing post. */
  deadlineInPast(): boolean {
    const v = this.form.controls.applicationDeadline.value;
    return !!v && v < this.today && v !== this.originalDeadline;
  }

  submit(): void {
    if (this.form.invalid || this.deadlineInPast()) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const payload: OpportunityRequest = {
      companyId: this.pickCompany() ? raw.companyId : null,
      title: raw.title!.trim(),
      description: raw.description!.trim(),
      requiredSkills: splitSkills(raw.requiredSkills),
      ctcLpa: Number(raw.ctcLpa),
      location: raw.location!.trim(),
      employmentType: raw.employmentType!,
      applicationDeadline: raw.applicationDeadline!,
      openings: Number(raw.openings),
      externalApplyUrl: raw.externalApplyUrl?.trim() || null,
    };

    this.saving.set(true);
    this.error.set(null);
    const request = this.postId
      ? this.opportunityService.update(this.postId, payload)
      : this.opportunityService.create(payload);

    request.subscribe({
      next: (saved) => {
        this.notify.success(this.postId ? 'Job post updated.' : `"${saved.title}" is now live.`);
        this.router.navigate(['/opportunities']);
      },
      error: (err) => {
        const fieldErrors = err?.error?.fieldErrors as Record<string, string> | undefined;
        this.error.set((fieldErrors && Object.values(fieldErrors).join(' ')) || err?.error?.error || 'Could not save the post.');
        this.saving.set(false);
      },
    });
  }
}
