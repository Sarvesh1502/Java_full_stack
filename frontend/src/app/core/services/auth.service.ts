import { Injectable, computed, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';

import { AuthResponse, CompleteProfileRequest, LoginRequest, RegisterRequest, Role } from '../models/auth.model';
import { environment } from '../../../environments/environment';

const API_BASE = `${environment.apiBaseUrl}/auth`;
const STORAGE_KEY = 'cpp_auth';

interface StoredAuth {
  token: string;
  email: string;
  role: Role;
  studentId?: number;
  companyId?: number;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private state = signal<StoredAuth | null>(this.readStorage());

  currentUser = computed(() => this.state());
  isLoggedIn = computed(() => this.state() !== null);
  isTpo = computed(() => this.state()?.role === 'TPO');
  isStudent = computed(() => this.state()?.role === 'STUDENT');
  isCompany = computed(() => this.state()?.role === 'COMPANY');
  /** May create job opportunity posts (TPO or a company account). */
  canPublish = computed(() => this.isTpo() || this.isCompany());
  needsProfile = computed(() => this.state()?.role === 'STUDENT' && !this.state()?.studentId);

  constructor(private http: HttpClient) {}

  register(request: RegisterRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${API_BASE}/register`, request).pipe(
      tap((res) => this.persist(res))
    );
  }

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${API_BASE}/login`, request).pipe(
      tap((res) => this.persist(res))
    );
  }

  /**
   * TPO only: creates another account (e.g. a COMPANY login) WITHOUT switching the
   * current session to it — unlike register(), the response is not persisted.
   */
  createAccount(request: RegisterRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${API_BASE}/register`, request);
  }

  completeProfile(request: CompleteProfileRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${API_BASE}/complete-profile`, request).pipe(
      tap((res) => this.persist(res))
    );
  }

  logout(): void {
    localStorage.removeItem(STORAGE_KEY);
    this.state.set(null);
  }

  getToken(): string | null {
    return this.state()?.token ?? null;
  }

  private persist(res: AuthResponse): void {
    const stored: StoredAuth = {
      token: res.token,
      email: res.email,
      role: res.role,
      studentId: res.studentId,
      companyId: res.companyId,
    };
    localStorage.setItem(STORAGE_KEY, JSON.stringify(stored));
    this.state.set(stored);
  }

  /** True when the stored JWT's exp claim is in the past (or the token is unreadable). */
  isTokenExpired(token: string | null | undefined): boolean {
    if (!token) return true;
    try {
      const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
      return typeof payload.exp === 'number' && payload.exp * 1000 <= Date.now();
    } catch {
      return true;
    }
  }

  private readStorage(): StoredAuth | null {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return null;
      const stored = JSON.parse(raw) as StoredAuth;
      if (this.isTokenExpired(stored.token)) {
        localStorage.removeItem(STORAGE_KEY);
        return null;
      }
      return stored;
    } catch {
      return null;
    }
  }
}
