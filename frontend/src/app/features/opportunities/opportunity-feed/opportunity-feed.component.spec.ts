import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { OpportunityFeedComponent } from './opportunity-feed.component';
import { Opportunity } from '../../../core/models/opportunity.model';
import { OpportunityService } from '../../../core/services/opportunity.service';
import { ApplicationService } from '../../../core/services/application.service';
import { AuthService } from '../../../core/services/auth.service';
import { ConfirmService } from '../../../core/services/confirm.service';
import { NotificationService } from '../../../core/services/notification.service';

function post(partial: Partial<Opportunity>): Opportunity {
  return {
    id: 1, title: 'Engineer', companyId: 1, companyName: 'Acme (Demo)', requiredSkills: [],
    eligibleBranches: [], postedBy: 'Placement Cell', likeCount: 0, likedByMe: false, canManage: false,
    applicationDeadline: '2999-01-01', postedAt: '2026-12-01T10:00:00Z', ...partial,
  };
}

const POSTS: Opportunity[] = [
  post({ id: 1, title: 'Associate Software Engineer', companyName: 'Nimbus Softworks (Demo)', location: 'Bengaluru',
    employmentType: 'FULL_TIME', requiredSkills: ['Java', 'SQL'], likeCount: 2, postedAt: '2026-11-01T10:00:00Z' }),
  post({ id: 2, title: 'Data Engineer Trainee', companyName: 'Kaveri Analytics (Demo)', location: 'Hyderabad',
    employmentType: 'INTERNSHIP', requiredSkills: ['Python', 'SQL'], likeCount: 5, postedAt: '2026-11-20T10:00:00Z' }),
  post({ id: 3, title: 'Service Engineer', companyName: 'Western Ghats Motors (Demo)', location: 'Mangaluru',
    employmentType: 'FULL_TIME', requiredSkills: ['C'], likeCount: 0, postedAt: '2026-12-01T10:00:00Z', canManage: true }),
];

function authStub(role: 'STUDENT' | 'TPO' | 'COMPANY' | null) {
  return {
    isLoggedIn: () => role !== null,
    isTpo: () => role === 'TPO',
    isStudent: () => role === 'STUDENT',
    isCompany: () => role === 'COMPANY',
    canPublish: () => role === 'TPO' || role === 'COMPANY',
    needsProfile: () => false,
    currentUser: () => (role ? { email: 'u@x.edu', role, token: 't', studentId: role === 'STUDENT' ? 7 : undefined } : null),
  };
}

describe('OpportunityFeedComponent', () => {
  let opportunities: jasmine.SpyObj<OpportunityService>;
  let notify: jasmine.SpyObj<NotificationService>;

  function setup(role: 'STUDENT' | 'TPO' | 'COMPANY' | null) {
    opportunities = jasmine.createSpyObj('OpportunityService', ['getAll', 'like', 'unlike', 'delete']);
    opportunities.getAll.and.returnValue(of(POSTS.map((p) => ({ ...p }))));
    notify = jasmine.createSpyObj('NotificationService', ['success', 'error']);
    const applications = jasmine.createSpyObj('ApplicationService', ['getByStudent', 'apply']);
    applications.getByStudent.and.returnValue(of([]));

    TestBed.configureTestingModule({
      imports: [OpportunityFeedComponent],
      providers: [
        provideRouter([]),
        { provide: OpportunityService, useValue: opportunities },
        { provide: ApplicationService, useValue: applications },
        { provide: AuthService, useValue: authStub(role) },
        { provide: ConfirmService, useValue: { ask: () => Promise.resolve(true) } },
        { provide: NotificationService, useValue: notify },
      ],
    });
    const fixture = TestBed.createComponent(OpportunityFeedComponent);
    fixture.detectChanges();
    return fixture;
  }

  it('renders one card per post, newest first', () => {
    const fixture = setup('STUDENT');
    const titles = [...fixture.nativeElement.querySelectorAll('.card .title')].map((e: Element) => e.textContent?.trim());
    expect(titles).toEqual(['Service Engineer', 'Data Engineer Trainee', 'Associate Software Engineer']);
  });

  it('searches by title or company and filters by location, skill and type', () => {
    const c = setup('STUDENT').componentInstance;
    c.search.set('kaveri');
    expect(c.visible().map((o) => o.id)).toEqual([2]);
    c.search.set('');
    c.location.set('Bengaluru');
    expect(c.visible().map((o) => o.id)).toEqual([1]);
    c.location.set('');
    c.skill.set('SQL');
    expect(c.visible().map((o) => o.id).sort()).toEqual([1, 2]);
    c.type.set('INTERNSHIP');
    expect(c.visible().map((o) => o.id)).toEqual([2]);
    c.clearFilters();
    expect(c.visible().length).toBe(3);
  });

  it('sorts by most liked', () => {
    const c = setup('STUDENT').componentInstance;
    c.sort.set('liked');
    expect(c.visible().map((o) => o.id)).toEqual([2, 1, 3]);
  });

  it('likes and unlikes using the counts returned by the server', () => {
    const fixture = setup('STUDENT');
    const c = fixture.componentInstance;
    opportunities.like.and.returnValue(of({ jobId: 3, likeCount: 1, likedByMe: true }));
    c.toggleLike(c.items().find((o) => o.id === 3)!);
    expect(opportunities.like).toHaveBeenCalledWith(3);
    let p3 = c.items().find((o) => o.id === 3)!;
    expect(p3.likeCount).toBe(1);
    expect(p3.likedByMe).toBeTrue();

    opportunities.unlike.and.returnValue(of({ jobId: 3, likeCount: 0, likedByMe: false }));
    c.toggleLike(p3);
    expect(opportunities.unlike).toHaveBeenCalledWith(3);
    p3 = c.items().find((o) => o.id === 3)!;
    expect(p3.likeCount).toBe(0);
    expect(p3.likedByMe).toBeFalse();
  });

  it('sends visitors to the login page instead of liking', () => {
    const fixture = setup(null);
    const router = TestBed.inject(Router);
    spyOn(router, 'navigate').and.returnValue(Promise.resolve(true));
    fixture.componentInstance.toggleLike(POSTS[0]);
    expect(opportunities.like).not.toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
  });

  it('shows the Create button and Edit/Delete only to authorised roles', () => {
    const student = setup('STUDENT').nativeElement as HTMLElement;
    expect(student.textContent).not.toContain('Create job post');

    TestBed.resetTestingModule();
    const company = setup('COMPANY').nativeElement as HTMLElement;
    expect(company.textContent).toContain('Create job post');
    // only post 3 has canManage = true
    expect(company.querySelectorAll('.text-action.danger').length).toBe(1);
  });
});
