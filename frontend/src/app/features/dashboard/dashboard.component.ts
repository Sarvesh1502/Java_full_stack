import { Component, OnInit, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { DashboardStats } from '../../core/models/dashboard.model';
import { DashboardService } from '../../core/services/dashboard.service';
import { LoadingSpinnerComponent } from '../../shared/components/loading-spinner/loading-spinner.component';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [LoadingSpinnerComponent, DecimalPipe, RouterLink],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.scss',
})
export class DashboardComponent implements OnInit {
  private dashboardService = inject(DashboardService);

  stats = signal<DashboardStats | null>(null);
  loading = signal(true);
  error = signal<string | null>(null);

  statusOrder = ['APPLIED', 'SHORTLISTED', 'INTERVIEW', 'OFFERED', 'REJECTED'];

  ngOnInit(): void {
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
