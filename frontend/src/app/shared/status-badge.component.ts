import { Component, computed, input, ChangeDetectionStrategy } from '@angular/core';
import { RequestStatus } from '../core/models';

const LABELS: Record<RequestStatus, string> = {
  DRAFT: 'Draft',
  SUBMITTED: 'In review',
  RETURNED: 'Returned',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
};

@Component({
  selector: 'app-status-badge',
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `<span [class]="'tag tag-' + status().toLowerCase()">{{ label() }}</span>`,
})
export class StatusBadgeComponent {
  readonly status = input.required<RequestStatus>();
  readonly label = computed(() => LABELS[this.status()]);
}

export const STATUS_LABELS = LABELS;
