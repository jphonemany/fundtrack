import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Analysis,
  Attachment,
  Dashboard,
  Program,
  RequestDetail,
  RequestInput,
  RequestStatus,
  RequestSummary,
} from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  dashboard(): Observable<Dashboard> {
    return this.http.get<Dashboard>('/api/dashboard');
  }

  programs(): Observable<Program[]> {
    return this.http.get<Program[]>('/api/programs');
  }

  requests(status?: RequestStatus | null): Observable<RequestSummary[]> {
    const params = status ? new HttpParams().set('status', status) : undefined;
    return this.http.get<RequestSummary[]>('/api/requests', { params });
  }

  request(id: number): Observable<RequestDetail> {
    return this.http.get<RequestDetail>(`/api/requests/${id}`);
  }

  create(input: RequestInput): Observable<RequestDetail> {
    return this.http.post<RequestDetail>('/api/requests', input);
  }

  update(id: number, input: RequestInput): Observable<RequestDetail> {
    return this.http.put<RequestDetail>(`/api/requests/${id}`, input);
  }

  submit(id: number): Observable<RequestDetail> {
    return this.http.post<RequestDetail>(`/api/requests/${id}/submit`, {});
  }

  decide(id: number, decision: 'approve' | 'reject' | 'return', comment: string): Observable<RequestDetail> {
    return this.http.post<RequestDetail>(`/api/requests/${id}/${decision}`, { comment });
  }

  analyze(id: number): Observable<Analysis> {
    return this.http.post<Analysis>(`/api/requests/${id}/analysis`, {});
  }

  upload(id: number, file: File): Observable<Attachment> {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<Attachment>(`/api/requests/${id}/attachments`, form);
  }

  download(id: number, attachmentId: number): Observable<Blob> {
    return this.http.get(`/api/requests/${id}/attachments/${attachmentId}`, { responseType: 'blob' });
  }
}

/** The server's problem-detail message, or a generic fallback. */
export function errorMessage(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) {
      return 'Cannot reach the server. Is the API running?';
    }
    return err.error?.detail ?? `Request failed (${err.status})`;
  }
  return 'Something went wrong';
}

export function fieldErrors(err: unknown): Record<string, string> {
  return err instanceof HttpErrorResponse ? (err.error?.errors ?? {}) : {};
}
