import { TestBed, fakeAsync, tick } from '@angular/core/testing';
import { HttpClient, HttpErrorResponse, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { API_TIMEOUT_MS, authInterceptor } from './auth.interceptor';
import { AuthService } from '../services/auth.service';
import { NotificationService } from '../services/notification.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { getToken: () => null, logout: () => undefined } },
        { provide: NotificationService, useValue: { error: () => undefined, success: () => undefined } },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('passes backend errors through unchanged (e.g. 401 on login)', () => {
    let status = -1;
    let message = '';
    http.post('/api/auth/login', {}).subscribe({
      error: (e: HttpErrorResponse) => { status = e.status; message = e.error?.error; },
    });
    backend.expectOne('/api/auth/login').flush({ error: 'Invalid email or password' }, { status: 401, statusText: 'Unauthorized' });
    expect(status).toBe(401);
    expect(message).toBe('Invalid email or password');
  });

  it('turns a network/CORS failure into a readable message', () => {
    let error: HttpErrorResponse | undefined;
    http.post('/api/auth/login', {}).subscribe({ error: (e) => (error = e) });
    backend.expectOne('/api/auth/login').error(new ProgressEvent('error'));
    expect(error?.status).toBe(0);
    expect(error?.error?.error).toContain('Cannot reach the server');
  });

  it('fails a request that never answers instead of hanging forever', fakeAsync(() => {
    let error: HttpErrorResponse | undefined;
    http.post('/api/auth/login', {}).subscribe({ error: (e) => (error = e) });
    const req = backend.expectOne('/api/auth/login');
    tick(API_TIMEOUT_MS + 1);
    expect(req.cancelled).toBeTrue();
    expect(error?.status).toBe(0);
    expect(error?.error?.error).toContain('did not respond in time');
  }));
});
