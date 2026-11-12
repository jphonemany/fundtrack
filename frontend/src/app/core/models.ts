export type Role = 'REQUESTER' | 'APPROVER' | 'ADMIN';
export type RequestStatus = 'DRAFT' | 'SUBMITTED' | 'RETURNED' | 'APPROVED' | 'REJECTED';
export type RequestAction = 'EDIT' | 'SUBMIT' | 'APPROVE' | 'RETURN' | 'REJECT' | 'UPLOAD';

export interface User {
  id: number;
  username: string;
  fullName: string;
  role: Role;
}

export interface LoginResponse {
  token: string;
  user: User;
}

export interface Program {
  id: number;
  code: string;
  name: string;
  fiscalYear: number;
  allocatedAmount: number;
}

export interface RequestSummary {
  id: number;
  title: string;
  programCode: string;
  programName: string;
  amount: number;
  fiscalYear: number;
  status: RequestStatus;
  requesterName: string;
  updatedAt: string;
}

export interface RequestEvent {
  id: number;
  action: 'CREATED' | 'UPDATED' | 'SUBMITTED' | 'APPROVED' | 'REJECTED' | 'RETURNED' | 'ATTACHMENT_ADDED';
  fromStatus: RequestStatus | null;
  toStatus: RequestStatus | null;
  comment: string | null;
  actorName: string;
  createdAt: string;
}

export interface Attachment {
  id: number;
  filename: string;
  contentType: string;
  sizeBytes: number;
  uploadedBy: string;
  uploadedAt: string;
}

export interface RequestDetail {
  id: number;
  title: string;
  program: Program;
  amount: number;
  fiscalYear: number;
  justification: string;
  status: RequestStatus;
  requester: User;
  createdAt: string;
  updatedAt: string;
  history: RequestEvent[];
  attachments: Attachment[];
  allowedActions: RequestAction[];
}

export interface RequestInput {
  title: string;
  programId: number;
  amount: number;
  fiscalYear: number;
  justification: string;
}

export interface ProgramBudget {
  programId: number;
  code: string;
  name: string;
  fiscalYear: number;
  allocated: number;
  approved: number;
  pending: number;
  remaining: number;
  utilizationPercent: number;
}

export interface Dashboard {
  totalAllocated: number;
  totalApproved: number;
  totalPending: number;
  awaitingReview: number;
  countsByStatus: Record<RequestStatus, number>;
  programs: ProgramBudget[];
}

export interface Analysis {
  summary: string;
  missingItems: string[];
  source: 'llm' | 'rules';
}
