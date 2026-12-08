import { TestBed } from '@angular/core/testing';
import { StatusBadgeComponent } from './status-badge.component';

describe('StatusBadgeComponent', () => {
  function render(status: string): HTMLElement {
    const fixture = TestBed.createComponent(StatusBadgeComponent);
    fixture.componentRef.setInput('status', status);
    fixture.detectChanges();
    return fixture.nativeElement.querySelector('span');
  }

  it('shows the label and class for a status', () => {
    const span = render('SUBMITTED');
    expect(span.textContent).toBe('In review');
    expect(span.className).toBe('tag tag-submitted');
  });

  it('updates when the status changes', () => {
    const fixture = TestBed.createComponent(StatusBadgeComponent);
    fixture.componentRef.setInput('status', 'DRAFT');
    fixture.detectChanges();
    fixture.componentRef.setInput('status', 'APPROVED');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toBe('Approved');
  });
});
