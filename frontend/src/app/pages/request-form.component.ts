import { Component, OnInit, inject, input, signal, ChangeDetectionStrategy } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Observable, switchMap } from 'rxjs';
import { ApiService, errorMessage, fieldErrors } from '../core/api.service';
import { Program, RequestDetail, RequestInput } from '../core/models';

@Component({
  selector: 'app-request-form',
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `
    <div class="page-header">
      <div>
        <div class="crumbs"><a routerLink="/requests">Requests</a> / {{ id() ? '#' + id() + ' / edit' : 'new' }}</div>
        <h1>{{ id() ? 'Edit request' : 'New funding request' }}</h1>
      </div>
    </div>

    <form class="panel form" [formGroup]="form" (ngSubmit)="save(false)">
      <label>
        Title
        <input formControlName="title" maxlength="200" placeholder="Short and specific, e.g. Replace end-of-life network switches" />
        @if (err('title')) { <span class="field-error">{{ err('title') }}</span> }
      </label>

      <div class="form-row">
        <label>
          Program
          <select formControlName="programId">
            <option [ngValue]="null" disabled>Select a program</option>
            @for (p of programs(); track p.id) {
              <option [ngValue]="p.id">{{ p.code }} · {{ p.name }}</option>
            }
          </select>
          @if (err('programId')) { <span class="field-error">{{ err('programId') }}</span> }
        </label>
        <label>
          Amount (USD)
          <input formControlName="amount" type="number" min="1" step="0.01" placeholder="0.00" />
          @if (err('amount')) { <span class="field-error">{{ err('amount') }}</span> }
        </label>
        <label>
          Fiscal year
          <input formControlName="fiscalYear" type="number" min="2020" max="2100" />
          @if (err('fiscalYear')) { <span class="field-error">{{ err('fiscalYear') }}</span> }
        </label>
      </div>

      <label>
        Justification
        <textarea formControlName="justification" rows="8" maxlength="4000"
          placeholder="What is needed, how the cost was estimated, when it is needed, and the mission impact if it is not funded."></textarea>
        <span class="hint">Say how you got the number, when you need it, and what happens if it isn't funded. ({{ form.value.justification?.length ?? 0 }}/4000)</span>
        @if (err('justification')) { <span class="field-error">{{ err('justification') }}</span> }
      </label>

      @if (error()) {
        <div class="alert alert-error">{{ error() }}</div>
      }

      <div class="actions">
        <button type="submit" class="btn" [disabled]="busy()">Save draft</button>
        <button type="button" class="btn btn-primary" [disabled]="busy()" (click)="save(true)">Save and submit</button>
      </div>
    </form>
  `,
})
export class RequestFormComponent implements OnInit {
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);

  /** Bound from the :id route parameter when editing. */
  readonly id = input<string>();

  readonly programs = signal<Program[]>([]);
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);
  private readonly serverErrors = signal<Record<string, string>>({});

  readonly form = this.fb.group({
    title: ['', [Validators.required, Validators.maxLength(200)]],
    programId: [null as number | null, Validators.required],
    amount: [null as number | null, [Validators.required, Validators.min(1)]],
    fiscalYear: [2027, [Validators.required, Validators.min(2020), Validators.max(2100)]],
    justification: ['', [Validators.required, Validators.minLength(20), Validators.maxLength(4000)]],
  });

  ngOnInit(): void {
    this.api.programs().subscribe((p) => this.programs.set(p));
    const id = this.id();
    if (id) {
      this.api.request(+id).subscribe((r) =>
        this.form.patchValue({
          title: r.title,
          programId: r.program.id,
          amount: r.amount,
          fiscalYear: r.fiscalYear,
          justification: r.justification,
        }),
      );
    }
  }

  err(field: string): string | null {
    const server = this.serverErrors()[field];
    if (server) {
      return server;
    }
    const c = this.form.get(field);
    if (!c || !c.invalid || !(c.touched || c.dirty)) {
      return null;
    }
    if (c.errors?.['required']) return 'Required';
    if (c.errors?.['minlength']) return `At least ${c.errors['minlength'].requiredLength} characters`;
    if (c.errors?.['min']) return `Must be at least ${c.errors['min'].min}`;
    if (c.errors?.['max']) return `Must be at most ${c.errors['max'].max}`;
    return 'Invalid value';
  }

  save(submit: boolean): void {
    this.form.markAllAsTouched();
    this.serverErrors.set({});
    if (this.form.invalid) {
      this.error.set('Fix the highlighted fields.');
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    const input = this.form.getRawValue() as unknown as RequestInput;
    const id = this.id();
    let call: Observable<RequestDetail> = id ? this.api.update(+id, input) : this.api.create(input);
    if (submit) {
      call = call.pipe(switchMap((r) => this.api.submit(r.id)));
    }
    call.subscribe({
      next: (r) => this.router.navigate(['/requests', r.id]),
      error: (e) => {
        this.serverErrors.set(fieldErrors(e));
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
