import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, inject, signal, ChangeDetectionStrategy } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Dashboard, RequestStatus, RequestSummary } from '../core/models';
import { STATUS_LABELS, StatusBadgeComponent } from '../shared/status-badge.component';

@Component({
  selector: 'app-dashboard',
  imports: [CurrencyPipe, RouterLink, StatusBadgeComponent],
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `
    <div class="page-header">
      <div>
        <h1>FY2027 budget</h1>
        <p class="muted small">Approved and pending amounts across all programs. Pending means submitted but not decided yet.</p>
      </div>
      <a class="btn btn-primary" routerLink="/requests/new">New request</a>
    </div>

    @if (error()) {
      <div class="alert alert-error">{{ error() }}</div>
    }

    @if (data(); as d) {
      <div class="summary-strip">
        <div><div class="k">Allocated</div><div class="v">{{ d.totalAllocated | currency: 'USD' : 'symbol' : '1.0-0' }}</div></div>
        <div><div class="k">Approved</div><div class="v">{{ d.totalApproved | currency: 'USD' : 'symbol' : '1.0-0' }}</div></div>
        <div><div class="k">Pending ({{ d.awaitingReview }} in review)</div><div class="v">{{ d.totalPending | currency: 'USD' : 'symbol' : '1.0-0' }}</div></div>
        <div><div class="k">Left to approve</div><div class="v">{{ d.totalAllocated - d.totalApproved | currency: 'USD' : 'symbol' : '1.0-0' }}</div></div>
      </div>

      <section class="panel flush">
        <div class="panel-head">
          <h2>By program</h2>
          <div class="key">
            <span><i style="background: var(--ok)"></i>approved</span>
            <span><i style="background: #9cb6da"></i>pending</span>
          </div>
        </div>
        <div class="table-wrap">
          <table class="table">
            <thead>
              <tr>
                <th>Program</th>
                <th class="num">Allocated</th>
                <th class="num">Approved</th>
                <th class="num">Pending</th>
                <th class="num">Remaining</th>
                <th>Used</th>
              </tr>
            </thead>
            <tbody>
              @for (p of d.programs; track p.programId) {
                <tr>
                  <td><span class="code">{{ p.code }}</span>&nbsp; {{ p.name }}</td>
                  <td class="num">{{ p.allocated | currency: 'USD' : 'symbol' : '1.0-0' }}</td>
                  <td class="num">{{ p.approved | currency: 'USD' : 'symbol' : '1.0-0' }}</td>
                  <td class="num">{{ p.pending | currency: 'USD' : 'symbol' : '1.0-0' }}</td>
                  <td class="num" [class.over]="p.approved + p.pending > p.allocated">{{ p.remaining | currency: 'USD' : 'symbol' : '1.0-0' }}</td>
                  <td><div class="used">
                    <div class="meter" [title]="p.utilizationPercent + '% approved'">
                      <i class="m-approved" [style.width.%]="pct(p.approved, p.allocated)"></i>
                      <i class="m-pending" [style.width.%]="pct(p.pending, p.allocated)"></i>
                    </div>
                    <span class="muted small">{{ p.utilizationPercent }}%</span></div>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </section>

      <div class="cols">
        <section class="panel">
          <h2>{{ auth.isReviewer() ? 'Waiting on you' : 'Your latest requests' }}</h2>
          @if (recent().length === 0) {
            <p class="muted">{{ auth.isReviewer() ? 'Nothing in the queue.' : "You haven't created any requests yet." }}</p>
          }
          <ul class="queue">
            @for (r of recent(); track r.id) {
              <li>
                <span><a [routerLink]="['/requests', r.id]">{{ r.title }}</a> <span class="muted small">{{ r.programCode }}</span></span>
                <span class="num">{{ r.amount | currency: 'USD' : 'symbol' : '1.0-0' }}</span>
              </li>
            }
          </ul>
        </section>
        <section class="panel">
          <h2>Requests by status</h2>
          <table class="counts">
            @for (s of statuses; track s) {
              <tr>
                <td><app-status-badge [status]="s" /></td>
                <td class="num"><a [routerLink]="['/requests']" [queryParams]="{ status: s }">{{ d.countsByStatus[s] }}</a></td>
              </tr>
            }
          </table>
        </section>
      </div>
    } @else if (!error()) {
      <p class="muted">Loading...</p>
    }
  `,
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(ApiService);
  readonly auth = inject(AuthService);

  readonly data = signal<Dashboard | null>(null);
  readonly recent = signal<RequestSummary[]>([]);
  readonly error = signal<string | null>(null);
  readonly statuses = Object.keys(STATUS_LABELS) as RequestStatus[];

  ngOnInit(): void {
    this.api.dashboard().subscribe({
      next: (d) => this.data.set(d),
      error: (e) => this.error.set(errorMessage(e)),
    });
    // Approvers care about their queue; requesters care about their own stuff.
    const filter = this.auth.isReviewer() ? 'SUBMITTED' : null;
    this.api.requests(filter).subscribe({
      next: (list) => this.recent.set(list.slice(0, 6)),
    });
  }

  pct(part: number, whole: number): number {
    return whole > 0 ? Math.min(100, (part / whole) * 100) : 0;
  }
}
