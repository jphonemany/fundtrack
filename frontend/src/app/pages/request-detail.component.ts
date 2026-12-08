import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, input, signal, ChangeDetectionStrategy } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { Analysis, Attachment, RequestDetail, RequestEvent } from '../core/models';
import { StatusBadgeComponent } from '../shared/status-badge.component';

type Decision = 'approve' | 'return' | 'reject';

const EVENT_TEXT: Record<RequestEvent['action'], string> = {
  CREATED: 'created the request',
  UPDATED: 'edited the request',
  SUBMITTED: 'submitted for review',
  APPROVED: 'approved the request',
  REJECTED: 'rejected the request',
  RETURNED: 'sent it back for changes',
  ATTACHMENT_ADDED: 'attached a file',
};

@Component({
  selector: 'app-request-detail',
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink, StatusBadgeComponent],
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `
    @if (r(); as r) {
      <div class="crumbs"><a routerLink="/requests">Requests</a> / #{{ r.id }}</div>
      <div class="page-header">
        <div>
          <h1>{{ r.title }}</h1>
          <app-status-badge [status]="r.status" />
        </div>
        <div class="amount">{{ r.amount | currency: 'USD' : 'symbol' : '1.0-0' }}</div>
      </div>

      @if (notice()) {
        <div class="alert alert-success">{{ notice() }}</div>
      }
      @if (error()) {
        <div class="alert alert-error">{{ error() }}</div>
      }

      <div class="detail-layout">
        <div class="stack">
          <section class="panel">
            <dl class="facts">
              <dt>Program</dt><dd><span class="code">{{ r.program.code }}</span> {{ r.program.name }}</dd>
              <dt>Requested by</dt><dd>{{ r.requester.fullName }}</dd>
              <dt>Fiscal year</dt><dd>{{ r.fiscalYear }}</dd>
              <dt>Program allocation</dt><dd>{{ r.program.allocatedAmount | currency: 'USD' : 'symbol' : '1.0-0' }}</dd>
              <dt>Last change</dt><dd>{{ r.updatedAt | date: 'MM/dd/yyyy h:mm a' }}</dd>
            </dl>
            <h3>Justification</h3>
            <p class="justification">{{ r.justification }}</p>

            <div class="actions">
              @if (can('EDIT')) {
                <a class="btn" [routerLink]="['/requests', r.id, 'edit']">Edit</a>
              }
              @if (can('SUBMIT')) {
                <button class="btn btn-primary" [disabled]="busy()" (click)="submit()">Submit for review</button>
              }
              @if (can('APPROVE')) {
                <button class="btn btn-ok" [disabled]="busy()" (click)="startDecision('approve')">Approve</button>
              }
              @if (can('RETURN')) {
                <button class="btn" [disabled]="busy()" (click)="startDecision('return')">Send back for changes</button>
              }
              @if (can('REJECT')) {
                <button class="btn btn-bad" [disabled]="busy()" (click)="startDecision('reject')">Reject</button>
              }
            </div>

            @if (decision(); as d) {
              <div class="decision-box">
                <label>
                  {{ d === 'approve' ? 'Comment (optional)' : 'Tell the requester why (required)' }}
                  <textarea rows="3" [(ngModel)]="comment" maxlength="1000"></textarea>
                </label>
                <div class="actions">
                  <button class="btn" [class.btn-ok]="d === 'approve'" [class.btn-bad]="d === 'reject'"
                    [class.btn-primary]="d === 'return'" [disabled]="busy()" (click)="confirmDecision(d)">
                    {{ confirmLabel[d] }}
                  </button>
                  <button class="btn" (click)="decision.set(null)">Cancel</button>
                </div>
              </div>
            }
          </section>

          <section class="panel">
            <div class="panel-head">
              <h2>Justification check</h2>
              <button class="btn btn-sm" [disabled]="analyzing()" (click)="analyze()">
                {{ analyzing() ? 'Checking...' : analysis() ? 'Check again' : 'Check justification' }}
              </button>
            </div>
            @if (analysis(); as a) {
              <div class="check-result">
                <p>{{ a.summary }}</p>
                @if (a.missingItems.length === 0) {
                  <p class="passed">Looks complete: mentions cost basis, timeline, and mission impact.</p>
                } @else {
                  <strong>Missing details</strong>
                  <ul>
                    @for (m of a.missingItems; track m) {
                      <li>{{ m }}</li>
                    }
                  </ul>
                }
                <p class="muted small">
                  @if (a.source === 'llm') {
                    Summary by a language model; any dollar figure it states has been checked against this request.
                  } @else {
                    Summary from built-in rules (no language model is configured).
                  }
                  The missing-detail list always comes from fixed rules.
                </p>
              </div>
            } @else {
              <p class="muted small">Looks for a cost basis, a timeline, and mission impact, the three things a request usually gets sent back for.</p>
            }
          </section>
        </div>

        <aside class="stack">
          <section class="panel">
            <h2>Files</h2>
            <ul class="files">
              @for (a of r.attachments; track a.id) {
                <li>
                  <button (click)="download(a)">{{ a.filename }}</button>
                  <span class="muted small">{{ size(a.sizeBytes) }}</span>
                </li>
              } @empty {
                <li class="muted">None attached.</li>
              }
            </ul>
            @if (can('UPLOAD')) {
              <label class="btn btn-sm upload-btn">
                {{ uploading() ? 'Uploading...' : 'Attach a file' }}
                <input type="file" hidden (change)="upload($event)" accept=".pdf,.png,.jpg,.jpeg,.txt,.csv,.xlsx,.docx" />
              </label>
              <div class="hint" style="margin-top: 6px">PDF, image, Office, CSV, or text. 10 MB max.</div>
            }
          </section>

          <section class="panel">
            <h2>History</h2>
            <table class="log">
              @for (e of r.history; track e.id) {
                <tr>
                  <td class="when">{{ e.createdAt | date: 'MM/dd h:mm a' }}</td>
                  <td>
                    {{ e.actorName }} {{ eventText(e) }}
                    @if (e.comment && e.action !== 'ATTACHMENT_ADDED') {
                      <div class="comment">"{{ e.comment }}"</div>
                    }
                  </td>
                </tr>
              }
            </table>
          </section>
        </aside>
      </div>
    } @else if (error()) {
      <div class="alert alert-error">{{ error() }}</div>
    } @else {
      <p class="muted">Loading...</p>
    }
  `,
})
export class RequestDetailComponent implements OnInit {
  private readonly api = inject(ApiService);

  readonly id = input.required<string>();

  readonly r = signal<RequestDetail | null>(null);
  readonly analysis = signal<Analysis | null>(null);
  readonly decision = signal<Decision | null>(null);
  readonly busy = signal(false);
  readonly analyzing = signal(false);
  readonly uploading = signal(false);
  readonly error = signal<string | null>(null);
  readonly notice = signal<string | null>(null);
  comment = '';

  readonly confirmLabel: Record<Decision, string> = {
    approve: 'Approve request',
    return: 'Send back',
    reject: 'Reject request',
  };

  ngOnInit(): void {
    this.api.request(+this.id()).subscribe({
      next: (r) => this.r.set(r),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  can(action: RequestDetail['allowedActions'][number]): boolean {
    return this.r()?.allowedActions.includes(action) ?? false;
  }

  submit(): void {
    this.run(this.api.submit(+this.id()), 'Submitted for review.');
  }

  startDecision(d: Decision): void {
    this.comment = '';
    this.error.set(null);
    this.decision.set(d);
  }

  confirmDecision(d: Decision): void {
    const messages: Record<Decision, string> = {
      approve: 'Request approved.',
      return: 'Sent back to the requester.',
      reject: 'Request rejected.',
    };
    this.run(this.api.decide(+this.id(), d, this.comment), messages[d]);
  }

  analyze(): void {
    this.analyzing.set(true);
    this.api.analyze(+this.id()).subscribe({
      next: (a) => {
        this.analysis.set(a);
        this.analyzing.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.analyzing.set(false);
      },
    });
  }

  upload(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;
    this.uploading.set(true);
    this.api.upload(+this.id(), file).subscribe({
      next: () => {
        input.value = '';
        this.uploading.set(false);
        this.reload('File attached.');
      },
      error: (e) => {
        input.value = '';
        this.uploading.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }

  download(a: Attachment): void {
    this.api.download(+this.id(), a.id).subscribe((blob) => {
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = a.filename;
      link.click();
      URL.revokeObjectURL(url);
    });
  }

  eventText(e: RequestEvent): string {
    return e.action === 'ATTACHMENT_ADDED' && e.comment ? `attached ${e.comment}` : EVENT_TEXT[e.action];
  }


  size(bytes: number): string {
    return bytes < 1024 ? `${bytes} B` : bytes < 1048576 ? `${(bytes / 1024).toFixed(0)} KB` : `${(bytes / 1048576).toFixed(1)} MB`;
  }

  private run(call: ReturnType<ApiService['submit']>, message: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    call.subscribe({
      next: (r) => {
        this.r.set(r);
        this.decision.set(null);
        this.busy.set(false);
        this.notice.set(message);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }

  private reload(message: string): void {
    this.api.request(+this.id()).subscribe((r) => {
      this.r.set(r);
      this.notice.set(message);
    });
  }
}
