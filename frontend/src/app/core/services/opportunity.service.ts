import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { LikeResponse, Opportunity, OpportunityRequest } from '../models/opportunity.model';
import { environment } from '../../../environments/environment';

const API_BASE = `${environment.apiBaseUrl}/opportunities`;

/** Job opportunity posts and likes. The JWT is added by authInterceptor. */
@Injectable({ providedIn: 'root' })
export class OpportunityService {
  private http = inject(HttpClient);

  getAll(): Observable<Opportunity[]> {
    return this.http.get<Opportunity[]>(API_BASE);
  }

  getById(id: number): Observable<Opportunity> {
    return this.http.get<Opportunity>(`${API_BASE}/${id}`);
  }

  create(request: OpportunityRequest): Observable<Opportunity> {
    return this.http.post<Opportunity>(API_BASE, request);
  }

  update(id: number, request: OpportunityRequest): Observable<Opportunity> {
    return this.http.put<Opportunity>(`${API_BASE}/${id}`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${API_BASE}/${id}`);
  }

  like(id: number): Observable<LikeResponse> {
    return this.http.post<LikeResponse>(`${API_BASE}/${id}/like`, {});
  }

  unlike(id: number): Observable<LikeResponse> {
    return this.http.delete<LikeResponse>(`${API_BASE}/${id}/like`);
  }
}
