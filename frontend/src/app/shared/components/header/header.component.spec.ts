import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { HeaderComponent } from './header.component';
import { AuthService } from '../../../core/services/auth.service';

function authStub(role: 'TPO' | 'STUDENT' | null) {
  return {
    isTpo: () => role === 'TPO',
    isStudent: () => role === 'STUDENT',
    isLoggedIn: () => role !== null,
    needsProfile: () => false,
    currentUser: () => (role ? { email: 'user@demo.edu', role, token: 't', studentId: role === 'STUDENT' ? 1 : undefined } : null),
    logout: () => undefined,
  };
}

describe('HeaderComponent', () => {
  let fixture: ComponentFixture<HeaderComponent>;
  let component: HeaderComponent;

  async function setup(role: 'TPO' | 'STUDENT' | null): Promise<void> {
    await TestBed.configureTestingModule({
      imports: [HeaderComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authStub(role) },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(HeaderComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  }

  beforeEach(async () => {
    await setup(null);
  });

  it('starts with the mobile menu closed', () => {
    expect(component.menuOpen).toBeFalse();
    expect(fixture.nativeElement.querySelector('nav.nav-open')).toBeNull();
  });

  it('opens and closes the mobile menu', () => {
    component.toggleMenu();
    fixture.detectChanges();
    expect(component.menuOpen).toBeTrue();
    expect(fixture.nativeElement.querySelector('nav.nav-open')).not.toBeNull();

    component.closeMenu();
    fixture.detectChanges();
    expect(component.menuOpen).toBeFalse();
    expect(fixture.nativeElement.querySelector('nav.nav-open')).toBeNull();
  });

  it('shows only public modules to visitors', () => {
    const nav = fixture.nativeElement.querySelector('nav') as HTMLElement;
    expect(nav.textContent).toContain('Jobs');
    expect(nav.textContent).toContain('Notices');
    expect(nav.textContent).not.toContain('Students');
    expect(nav.textContent).not.toContain('Dashboard');
  });
});

describe('HeaderComponent (TPO)', () => {
  it('shows TPO management links', async () => {
    TestBed.resetTestingModule();
    await TestBed.configureTestingModule({
      imports: [HeaderComponent],
      providers: [provideRouter([]), { provide: AuthService, useValue: authStub('TPO') }],
    }).compileComponents();
    const fixture = TestBed.createComponent(HeaderComponent);
    fixture.detectChanges();
    const nav = fixture.nativeElement.querySelector('nav') as HTMLElement;
    expect(nav.textContent).toContain('Dashboard');
    expect(nav.textContent).toContain('Students');
    expect(nav.textContent).toContain('Applications');
  });
});

describe('HeaderComponent (student)', () => {
  it('shows student self-service links', async () => {
    TestBed.resetTestingModule();
    await TestBed.configureTestingModule({
      imports: [HeaderComponent],
      providers: [provideRouter([]), { provide: AuthService, useValue: authStub('STUDENT') }],
    }).compileComponents();
    const fixture = TestBed.createComponent(HeaderComponent);
    fixture.detectChanges();
    const nav = fixture.nativeElement.querySelector('nav') as HTMLElement;
    expect(nav.textContent).toContain('My Applications');
    expect(nav.textContent).toContain('My Profile');
    expect(nav.textContent).not.toContain('Dashboard');
  });
});
