import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { AcademicChangeRequest, Student } from '../models/student.model';
import { environment } from '../../../environments/environment';

const API_BASE = `${environment.apiBaseUrl}/students`;

@Injectable({ providedIn: 'root' })
export class StudentService {
  constructor(private http: HttpClient) {}

  getAll(): Observable<Student[]> {
    return this.http.get<Student[]>(API_BASE);
  }

  getById(id: number): Observable<Student> {
    return this.http.get<Student>(`${API_BASE}/${id}`);
  }

  getSupportedBranches(): Observable<string[]> { return this.http.get<string[]>(`${API_BASE}/branches`); }
  getMyAcademicChangeRequests(): Observable<AcademicChangeRequest[]> { return this.http.get<AcademicChangeRequest[]>(`${API_BASE}/me/academic-change-requests`); }
  submitAcademicChange(request: { rollNumber?: string; branch?: string; cgpa?: number; backlogs?: number; graduationYear?: number }): Observable<AcademicChangeRequest> {
    return this.http.post<AcademicChangeRequest>(`${API_BASE}/me/academic-change-requests`, request);
  }
  getAcademicChangeRequests(): Observable<AcademicChangeRequest[]> { return this.http.get<AcademicChangeRequest[]>(`${API_BASE}/academic-change-requests`); }
  approveAcademicChange(id: number): Observable<AcademicChangeRequest> { return this.http.put<AcademicChangeRequest>(`${API_BASE}/academic-change-requests/${id}/approve`, {}); }
  rejectAcademicChange(id: number, reason: string): Observable<AcademicChangeRequest> { return this.http.put<AcademicChangeRequest>(`${API_BASE}/academic-change-requests/${id}/reject`, { reason }); }

  create(student: Student): Observable<Student> {
    return this.http.post<Student>(API_BASE, student);
  }

  update(id: number, student: Student): Observable<Student> {
    return this.http.put<Student>(`${API_BASE}/${id}`, student);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${API_BASE}/${id}`);
  }

  bulkImport(file: File): Observable<{ imported: number; skipped: number; errors: string[] }> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http.post<{ imported: number; skipped: number; errors: string[] }>(
      `${API_BASE}/bulk-import`,
      formData
    );
  }
}
