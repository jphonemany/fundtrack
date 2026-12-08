import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { RequestStatus, RequestSummary } from '../core/models';
import { STATUS_LABELS, StatusBadgeComponent } from '../shared/status-badge.component';

@Component({
  selector: 'app-request-list',
  imports: [CurrencyPipe, DatePipe, RouterLink, StatusBadgeComponent],
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `
    <div class="page-header">
      <div>
        <h1>{{ auth.isReviewer() ? 'Funding requests' : 'My requests' }}</h1>
        <p class="muted small">
          {{ auth.isReviewer() ? 'Every request across all programs.' : 'Only requests you created are shown here.' }}
        </p>
      </div>
      <a class="btn btn-primary" routerLink="/requests/new">New request</a>
    </div>

    @if (error()) {
      <div class="alert alert-error">{{ error() }}</div>
    }

    <section class="panel flush">
      <div class="tabs">
        <button [class.active]="!status()" (click)="setStatus(null)">All</button>
        @for (s of statuses; track s) {
          <button [class.active]="status() === s" (click)="setStatus(s)">{{ labels[s] }}</button>
        }
      </div>
      <div class="table-wrap">
        <table class="table">
          <thead>
            <tr>
              <th style="width: 60px">ID</th>
              <th>Title</th>
              <th>Program</th>
              <th class="num">Amount</th>
              <th>Status</th>
              @if (auth.isReviewer()) {
                <th>Requested by</th>
              }
              <th>Last change</th>
            </tr>
          </thead>
          <tbody>
            @for (r of rows(); track r.id) {
              <tr>
                <td class="muted">{{ r.id }}</td>
                <td><a [routerLink]="['/requests', r.id]">{{ r.title }}</a></td>
                <td><span class="code">{{ r.programCode }}</span></td>
                <td class="num">{{ r.amount | currency: 'USD' : 'symbol' : '1.0-0' }}</td>
                <td><app-status-badge [status]="r.status" /></td>
                @if (auth.isReviewer()) {
                  <td>{{ r.requesterName }}</td>
                }
                <td class="muted">{{ r.updatedAt | date: 'MM/dd/yyyy' }}</td>
              </tr>
            } @empty {
              <tr>
                <td [attr.colspan]="auth.isReviewer() ? 7 : 6" class="empty">No {{ status() ? labels[status()!].toLowerCase() : '' }} requests.</td>
              </tr>
            }
          </tbody>
          @if (rows().length > 1) {
            <tfoot>
              <tr>
                <td colspan="3">{{ rows().length }} requests</td>
                <td class="num">{{ total() | currency: 'USD' : 'symbol' : '1.0-0' }}</td>
                <td [attr.colspan]="auth.isReviewer() ? 3 : 2"></td>
              </tr>
            </tfoot>
          }
        </table>
      </div>
    </section>
  `,
})
export class RequestListComponent implements OnInit {
  private readonly api = inject(ApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  readonly auth = inject(AuthService);

  readonly rows = signal<RequestSummary[]>([]);
  readonly status = signal<RequestStatus | null>(null);
  readonly error = signal<string | null>(null);
  readonly statuses = Object.keys(STATUS_LABELS) as RequestStatus[];
  readonly labels = STATUS_LABELS;

  ngOnInit(): void {
    // Keep the filter in the URL so the dashboard can link straight to "Returned", etc.
    this.route.queryParamMap.subscribe((params) => {
      this.status.set((params.get('status') as RequestStatus) || null);
      this.load();
    });
  }

  setStatus(s: RequestStatus | null): void {
    this.router.navigate([], { queryParams: { status: s }, replaceUrl: true });
  }

  total(): number {
    return this.rows().reduce((sum, r) => sum + r.amount, 0);
  }

  private load(): void {
    this.api.requests(this.status()).subscribe({
      next: (list) => {
        this.rows.set(list);
        this.error.set(null);
      },
      error: (e) => this.error.set(errorMessage(e)),
    });
  }
}
