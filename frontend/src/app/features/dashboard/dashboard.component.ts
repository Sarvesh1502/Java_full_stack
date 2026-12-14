import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { DashboardStats } from '../../core/models/dashboard.model';
import { DashboardService } from '../../core/services/dashboard.service';
import { LoadingSpinnerComponent } from '../../shared/components/loading-spinner/loading-spinner.component';
import { AcademicChangeRequest } from '../../core/models/student.model';
import { StudentService } from '../../core/services/student.service';
import { NotificationService } from '../../core/services/notification.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [LoadingSpinnerComponent, DecimalPipe, DatePipe, RouterLink],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.scss',
})
export class DashboardComponent implements OnInit {
  private dashboardService = inject(DashboardService);
  private studentService = inject(StudentService);
  private notify = inject(NotificationService);

  stats = signal<DashboardStats | null>(null);
  loading = signal(true);
  error = signal<string | null>(null);
  academicRequests = signal<AcademicChangeRequest[]>([]);
  rejectionReasons = signal<Record<number, string>>({});
  processingRequestIds = signal<number[]>([]);
  academicError = signal<string | null>(null);

  statusOrder = ['APPLIED', 'SHORTLISTED', 'INTERVIEW', 'OFFERED', 'REJECTED'];

  ngOnInit(): void {
    this.loadAcademicRequests();
    this.dashboardService.getStats().subscribe({
      next: (stats) => {
        this.stats.set(stats);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Could not load dashboard stats.');
        this.loading.set(false);
      },
    });
  }

  loadAcademicRequests(): void {
    this.studentService.getAcademicChangeRequests().subscribe({
      next: (requests) => this.academicRequests.set(requests),
      error: (err) => this.academicError.set(err?.error?.error || 'Could not load academic change requests.'),
    });
  }

  setRejectionReason(id: number, value: string): void {
    this.rejectionReasons.update((all) => ({ ...all, [id]: value }));
  }

  approveAcademicRequest(id: number): void {
    this.processingRequestIds.update((ids) => [...ids, id]);
    this.studentService.approveAcademicChange(id).subscribe({
      next: () => { this.notify.success('Academic change approved.'); this.loadAcademicRequests(); this.finishAcademicAction(id); },
      error: (err) => { this.academicError.set(err?.error?.error || 'Could not approve request.'); this.finishAcademicAction(id); },
    });
  }

  rejectAcademicRequest(id: number): void {
    const reason = (this.rejectionReasons()[id] || '').trim();
    if (!reason) { this.academicError.set('Enter a rejection reason before rejecting a request.'); return; }
    this.processingRequestIds.update((ids) => [...ids, id]);
    this.studentService.rejectAcademicChange(id, reason).subscribe({
      next: () => { this.notify.success('Academic change rejected.'); this.loadAcademicRequests(); this.finishAcademicAction(id); },
      error: (err) => { this.academicError.set(err?.error?.error || 'Could not reject request.'); this.finishAcademicAction(id); },
    });
  }

  private finishAcademicAction(id: number): void {
    this.processingRequestIds.update((ids) => ids.filter((value) => value !== id));
  }

  changedAcademicFields(request: AcademicChangeRequest): string[] {
    const fields: string[] = [];
    if (request.requestedRollNumber != null) fields.push('Roll number');
    if (request.requestedBranch != null) fields.push('Branch');
    if (request.requestedCgpa != null) fields.push('CGPA');
    if (request.requestedBacklogs != null) fields.push('Backlogs');
    if (request.requestedGraduationYear != null) fields.push('Graduation year');
    return fields;
  }

  /** Sorted (desc) key/value pairs for a breakdown map; tolerant of older backends that omit it. */
  entries(map: Record<string, number> | undefined): { key: string; value: number }[] {
    return Object.entries(map ?? {})
      .map(([key, value]) => ({ key, value }))
      .sort((a, b) => b.value - a.value);
  }

  maxOf(map: Record<string, number> | undefined): number {
    return Math.max(1, ...Object.values(map ?? {}));
  }

  maxStatusCount(): number {
    const stats = this.stats();
    if (!stats) return 1;
    return Math.max(1, ...Object.values(stats.applicationsByStatus));
  }
}
