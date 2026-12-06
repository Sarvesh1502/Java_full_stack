import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import {
  EMPLOYMENT_TYPES,
  Opportunity,
  employmentTypeLabel,
} from '../../../core/models/opportunity.model';
import { OpportunityService } from '../../../core/services/opportunity.service';
import { ApplicationService } from '../../../core/services/application.service';
import { AuthService } from '../../../core/services/auth.service';
import { ConfirmService } from '../../../core/services/confirm.service';
import { NotificationService } from '../../../core/services/notification.service';
import { LoadingSpinnerComponent } from '../../../shared/components/loading-spinner/loading-spinner.component';

type SortKey = 'latest' | 'liked' | 'deadline';

@Component({
  selector: 'app-opportunity-feed',
  standalone: true,
  imports: [RouterLink, FormsModule, DatePipe, DecimalPipe, LoadingSpinnerComponent],
  templateUrl: './opportunity-feed.component.html',
  styleUrl: './opportunity-feed.component.scss',
})
export class OpportunityFeedComponent implements OnInit {
  private opportunityService = inject(OpportunityService);
  private applicationService = inject(ApplicationService);
  private confirmService = inject(ConfirmService);
  private notify = inject(NotificationService);
  private router = inject(Router);
  auth = inject(AuthService);

  readonly employmentTypes = EMPLOYMENT_TYPES;
  readonly typeLabel = employmentTypeLabel;

  items = signal<Opportunity[]>([]);
  loading = signal(true);
  error = signal<string | null>(null);
  likingIds = signal<Set<number>>(new Set());
  appliedJobIds = signal<Set<number>>(new Set());
  applyingId = signal<number | null>(null);

  search = signal('');
  location = signal('');
  skill = signal('');
  type = signal('');
  sort = signal<SortKey>('latest');

  locations = computed(() => uniqueSorted(this.items().map((o) => o.location)));
  skills = computed(() => uniqueSorted(this.items().flatMap((o) => o.requiredSkills)));

  hasFilters = computed(() => !!(this.search().trim() || this.location() || this.skill() || this.type()));

  visible = computed(() => {
    const term = this.search().trim().toLowerCase();
    const location = this.location();
    const skill = this.skill().toLowerCase();
    const type = this.type();

    const filtered = this.items().filter((o) =>
      (!term || o.title.toLowerCase().includes(term) || o.companyName.toLowerCase().includes(term))
      && (!location || o.location === location)
      && (!skill || o.requiredSkills.some((s) => s.toLowerCase() === skill))
      && (!type || o.employmentType === type));

    const byLatest = (a: Opportunity, b: Opportunity) =>
      (b.postedAt ?? '').localeCompare(a.postedAt ?? '') || b.id - a.id;
    const sorters: Record<SortKey, (a: Opportunity, b: Opportunity) => number> = {
      latest: byLatest,
      liked: (a, b) => b.likeCount - a.likeCount || byLatest(a, b),
      deadline: (a, b) =>
        (a.applicationDeadline ?? '9999').localeCompare(b.applicationDeadline ?? '9999') || byLatest(a, b),
    };
    return [...filtered].sort(sorters[this.sort()]);
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.opportunityService.getAll().subscribe({
      next: (items) => {
        this.items.set(items);
        this.loading.set(false);
        this.loadAppliedState();
      },
      error: (err) => {
        this.error.set(err?.error?.error || 'Could not load job opportunities.');
        this.loading.set(false);
      },
    });
  }

  clearFilters(): void {
    this.search.set('');
    this.location.set('');
    this.skill.set('');
    this.type.set('');
  }

  toggleLike(o: Opportunity): void {
    if (!this.auth.isLoggedIn()) {
      this.notify.error('Log in to like job opportunities.');
      this.router.navigate(['/login']);
      return;
    }
    if (this.likingIds().has(o.id)) return;

    this.setLiking(o.id, true);
    const request = o.likedByMe ? this.opportunityService.unlike(o.id) : this.opportunityService.like(o.id);
    request.subscribe({
      next: (res) => {
        // Use the server's numbers so the count always matches the database.
        this.items.update((list) => list.map((x) =>
          x.id === res.jobId ? { ...x, likeCount: res.likeCount, likedByMe: res.likedByMe } : x));
        this.setLiking(o.id, false);
      },
      error: (err) => {
        this.notify.error(err?.error?.error || 'Could not update your like. Please try again.');
        this.setLiking(o.id, false);
      },
    });
  }

  /** Deadline is inclusive: applications close at the end of the deadline day. */
  isClosed(o: Opportunity): boolean {
    if (!o.applicationDeadline) return false;
    return o.applicationDeadline < todayIso();
  }

  daysLeft(o: Opportunity): number | null {
    if (!o.applicationDeadline) return null;
    const ms = Date.parse(o.applicationDeadline + 'T23:59:59') - Date.now();
    return Math.max(0, Math.ceil(ms / 86_400_000));
  }

  canApplyInApp(o: Opportunity): boolean {
    return this.auth.isStudent() && !this.auth.needsProfile() && !o.externalApplyUrl && !this.isClosed(o);
  }

  apply(o: Opportunity): void {
    const studentId = this.auth.currentUser()?.studentId;
    if (!studentId) return;

    this.applyingId.set(o.id);
    this.applicationService.apply({ studentId, jobId: o.id }).subscribe({
      next: () => {
        this.notify.success(`Applied to ${o.title} at ${o.companyName}.`);
        this.applyingId.set(null);
        this.appliedJobIds.update((s) => new Set(s).add(o.id));
      },
      error: (err) => {
        this.notify.error(err?.error?.error || 'Could not apply.');
        this.applyingId.set(null);
      },
    });
  }

  async remove(o: Opportunity): Promise<void> {
    const ok = await this.confirmService.ask({
      title: 'Delete job post',
      message: `Delete "${o.title}" (${o.companyName})? Its likes are removed too. This fails if students have already applied.`,
      confirmLabel: 'Delete',
      danger: true,
    });
    if (!ok) return;

    this.opportunityService.delete(o.id).subscribe({
      next: () => {
        this.notify.success(`"${o.title}" deleted.`);
        this.items.update((list) => list.filter((x) => x.id !== o.id));
      },
      error: (err) => this.notify.error(err?.error?.error || 'Could not delete the post.'),
    });
  }

  monogram(name: string): string {
    return name.replace(/\(.*?\)/g, '').trim().split(/\s+/).slice(0, 2).map((w) => w[0]).join('').toUpperCase();
  }

  private loadAppliedState(): void {
    const studentId = this.auth.currentUser()?.studentId;
    if (!this.auth.isStudent() || !studentId) return;
    this.applicationService.getByStudent(studentId).subscribe({
      next: (apps) => this.appliedJobIds.set(new Set(apps.map((a) => a.job.id!))),
      error: () => undefined, // feed still works without the "Applied" markers
    });
  }

  private setLiking(id: number, on: boolean): void {
    this.likingIds.update((s) => {
      const next = new Set(s);
      if (on) next.add(id); else next.delete(id);
      return next;
    });
  }
}

function uniqueSorted(values: (string | null | undefined)[]): string[] {
  const map = new Map<string, string>();
  for (const v of values) {
    const t = v?.trim();
    if (t && !map.has(t.toLowerCase())) map.set(t.toLowerCase(), t);
  }
  return [...map.values()].sort((a, b) => a.localeCompare(b));
}

function todayIso(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}
