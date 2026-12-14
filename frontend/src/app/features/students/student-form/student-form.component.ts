import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { StudentService } from '../../../core/services/student.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { AcademicChangeRequest, Student } from '../../../core/models/student.model';

@Component({
  selector: 'app-student-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, DatePipe],
  templateUrl: './student-form.component.html',
  styleUrl: './student-form.component.scss',
})
export class StudentFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private studentService = inject(StudentService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private auth = inject(AuthService);
  private notify = inject(NotificationService);

  studentId: number | null = null;
  /** Student editing their own profile at /profile. Academic changes are approval-gated. */
  selfMode = false;
  loading = signal(false);
  saving = signal(false);
  error = signal<string | null>(null);
  academicError = signal<string | null>(null);
  branches = signal<string[]>([]);
  approvedBranch = signal<string | null>(null);
  approvedCgpa = signal<number | null>(null);
  academicRequests = signal<AcademicChangeRequest[]>([]);
  submittingAcademic = signal(false);

  form = this.fb.nonNullable.group({
    name: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    phone: [''],
    rollNumber: [''],
    branch: [''],
    graduationYear: [null as number | null],
    cgpa: [null as number | null, [Validators.min(0), Validators.max(10)]],
    backlogs: [0, [Validators.min(0)]],
    skills: [''], // comma-separated in the UI
    resumeUrl: [''],
  });

  isInvalid(controlName: string): boolean {
    const control = this.form.get(controlName);
    return !!control && control.invalid && (control.dirty || control.touched);
  }

  ngOnInit(): void {
    this.selfMode = !!this.route.snapshot.data['selfProfile'];
    const idParam = this.route.snapshot.paramMap.get('id');

    if (this.selfMode) {
      const own = this.auth.currentUser()?.studentId;
      if (!own) {
        this.router.navigate(['/complete-profile']);
        return;
      }
      this.studentId = own;
      // Eligibility-related data is maintained by the placement cell.
      ['name', 'email', 'rollNumber', 'graduationYear', 'backlogs']
        .forEach((c) => this.form.get(c)!.disable());
      this.studentService.getSupportedBranches().subscribe({
        next: (branches) => { this.branches.set(branches); this.canonicalizeBranch(branches); },
      });
      this.loadAcademicRequests();
    } else if (idParam) {
      this.studentId = Number(idParam);
    }

    if (this.studentId) {
      this.loading.set(true);
      this.studentService.getById(this.studentId).subscribe({
        next: (s) => {
          this.approvedBranch.set(s.branch || null);
          this.approvedCgpa.set(s.cgpa ?? null);
          this.form.patchValue({
            ...s,
            skills: (s.skills || []).join(', '),
          });
          this.canonicalizeBranch(this.branches());
          this.loading.set(false);
        },
        error: (err) => {
          this.error.set(err?.error?.error || 'Could not load the student profile.');
          this.loading.set(false);
        },
      });
    }
  }

  loadAcademicRequests(): void {
    this.studentService.getMyAcademicChangeRequests().subscribe({
      next: (requests) => this.academicRequests.set(requests),
      error: () => this.academicError.set('Could not load academic change request history.'),
    });
  }

  hasPendingAcademicRequest(): boolean {
    return this.academicRequests().some((request) => request.status === 'PENDING');
  }

  private canonicalizeBranch(branches: string[]): void {
    const current = this.form.controls.branch.value;
    const matching = branches.find((branch) => branch.toLowerCase() === current.toLowerCase());
    if (matching && matching !== current) this.form.controls.branch.setValue(matching);
  }

  submitAcademicChange(): void {
    const branch = this.form.controls.branch.value;
    const cgpa = this.form.controls.cgpa.value;
    if (!branch || cgpa == null || cgpa < 0 || cgpa > 10 || !this.branches().some((b) => b === branch)) {
      this.academicError.set('Choose a supported branch and enter a CGPA from 0 to 10.');
      return;
    }
    if (this.hasPendingAcademicRequest()) return;
    this.submittingAcademic.set(true);
    this.academicError.set(null);
    this.studentService.submitAcademicChange(branch, cgpa).subscribe({
      next: () => {
        this.notify.success('Academic change request submitted for TPO review.');
        this.submittingAcademic.set(false);
        this.loadAcademicRequests();
      },
      error: (err) => {
        this.academicError.set(err?.error?.error || 'Could not submit academic change request.');
        this.submittingAcademic.set(false);
      },
    });
  }

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const payload: Student = {
      name: raw.name,
      email: raw.email,
      phone: raw.phone || undefined,
      rollNumber: raw.rollNumber || undefined,
      branch: raw.branch || undefined,
      resumeUrl: raw.resumeUrl || undefined,
      graduationYear: raw.graduationYear ?? undefined,
      cgpa: raw.cgpa ?? undefined,
      backlogs: raw.backlogs ?? 0,
      skills: (raw.skills || '')
        .split(',')
        .map((s) => s.trim())
        .filter((s) => s.length > 0),
    };

    this.saving.set(true);
    this.error.set(null);

    const req = this.studentId
      ? this.studentService.update(this.studentId, payload)
      : this.studentService.create(payload);

    req.subscribe({
      next: () => {
        if (this.selfMode) {
          this.notify.success('Profile updated.');
          this.saving.set(false);
          this.form.markAsPristine();
        } else {
          this.notify.success(this.studentId ? 'Student updated.' : 'Student added.');
          this.router.navigate(['/students']);
        }
      },
      error: (err) => {
        this.error.set(err?.error?.error || 'Could not save student.');
        this.saving.set(false);
      },
    });
  }
}
