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
  approvedRollNumber = signal<string | null>(null);
  approvedBacklogs = signal<number | null>(null);
  approvedGraduationYear = signal<number | null>(null);
  academicRequests = signal<AcademicChangeRequest[]>([]);
  submittingAcademic = signal(false);

  form = this.fb.nonNullable.group({
    name: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    phone: [''],
    rollNumber: ['', [Validators.maxLength(40)]],
    branch: [''],
    graduationYear: [null as number | null, [Validators.min(1990), Validators.max(2100)]],
    cgpa: [null as number | null, [Validators.min(0), Validators.max(10)]],
    backlogs: [0 as number | null, [Validators.min(0)]],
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
      // Identity fields remain read-only; academic values are editable for requests.
      ['name', 'email']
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
          this.approvedRollNumber.set(s.rollNumber || null);
          this.approvedBacklogs.set(s.backlogs ?? 0);
          this.approvedGraduationYear.set(s.graduationYear ?? null);
          this.form.patchValue({
            ...s,
            backlogs: s.backlogs ?? 0,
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
    if (this.hasPendingAcademicRequest()) return;
    const raw = this.form.getRawValue();
    const request: { rollNumber?: string; branch?: string; cgpa?: number; backlogs?: number; graduationYear?: number } = {};
    const currentRoll = this.approvedRollNumber() || '';
    const proposedRoll = raw.rollNumber.trim();
    if (proposedRoll !== currentRoll.trim()) {
      if (!proposedRoll || proposedRoll.length > 40) {
        this.academicError.set('A changed roll number must be non-empty and at most 40 characters.');
        return;
      }
      request.rollNumber = proposedRoll;
    }

    const currentBranch = this.approvedBranch() || '';
    const proposedBranch = raw.branch.trim();
    if (proposedBranch.toLowerCase() !== currentBranch.trim().toLowerCase()) {
      const supportedBranch = this.branches().find((branch) => branch === proposedBranch);
      if (!proposedBranch || !supportedBranch) {
        this.academicError.set('Choose a supported branch.');
        return;
      }
      request.branch = supportedBranch;
    }

    const currentCgpa = this.approvedCgpa();
    if (raw.cgpa == null && currentCgpa != null) {
      this.academicError.set('CGPA cannot be cleared in a change request.');
      return;
    }
    if (raw.cgpa != null && raw.cgpa !== currentCgpa) {
      if (!Number.isFinite(raw.cgpa) || raw.cgpa < 0 || raw.cgpa > 10) {
        this.academicError.set('CGPA must be between 0 and 10.');
        return;
      }
      request.cgpa = raw.cgpa;
    }

    const currentBacklogs = this.approvedBacklogs();
    if (raw.backlogs == null && currentBacklogs != null) {
      this.academicError.set('Backlogs cannot be cleared in a change request.');
      return;
    }
    if (raw.backlogs != null && raw.backlogs !== currentBacklogs) {
      if (!Number.isInteger(raw.backlogs) || raw.backlogs < 0) {
        this.academicError.set('Backlogs must be a non-negative whole number.');
        return;
      }
      request.backlogs = raw.backlogs;
    }

    const currentGraduationYear = this.approvedGraduationYear();
    if (raw.graduationYear == null && currentGraduationYear != null) {
      this.academicError.set('Graduation year cannot be cleared in a change request.');
      return;
    }
    if (raw.graduationYear != null && raw.graduationYear !== currentGraduationYear) {
      if (!Number.isInteger(raw.graduationYear) || raw.graduationYear < 1990 || raw.graduationYear > 2100) {
        this.academicError.set('Graduation year must be between 1990 and 2100.');
        return;
      }
      request.graduationYear = raw.graduationYear;
    }

    if (Object.keys(request).length === 0) {
      this.academicError.set('Change at least one academic value before submitting.');
      return;
    }
    this.submittingAcademic.set(true);
    this.academicError.set(null);
    this.studentService.submitAcademicChange(request).subscribe({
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
    if (!this.selfMode && this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const payload: Student = {
      name: raw.name,
      email: raw.email,
      phone: raw.phone || undefined,
      // Academic inputs in self mode are proposals only. Keep the profile-save
      // request anchored to approved values; the separate request API handles drafts.
      rollNumber: this.selfMode ? this.approvedRollNumber() ?? undefined : raw.rollNumber || undefined,
      branch: this.selfMode ? this.approvedBranch() ?? undefined : raw.branch || undefined,
      resumeUrl: raw.resumeUrl || undefined,
      graduationYear: this.selfMode ? this.approvedGraduationYear() ?? undefined : raw.graduationYear ?? undefined,
      cgpa: this.selfMode ? this.approvedCgpa() ?? undefined : raw.cgpa ?? undefined,
      backlogs: this.selfMode ? this.approvedBacklogs() ?? 0 : raw.backlogs ?? 0,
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
