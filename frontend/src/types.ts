export type Source = 'MANUAL' | 'HH';
export type ResumeStatus = 'READY' | 'NO_TEXT';
export type CheckStatus = 'QUEUED' | 'RUNNING' | 'COMPLETED' | 'COMPLETED_WITH_ERRORS' | 'FAILED';
export type CriterionStatus = 'MATCHED' | 'NOT_MATCHED' | 'INSUFFICIENT_DATA';
export interface Profile {
  id: number;
  name: string;
  email: string;
}
export interface Criterion {
  id?: number;
  text: string;
}
export interface Vacancy {
  id: number;
  name: string;
  archived: boolean;
  criteriaCount?: number;
  criteria: Criterion[];
}
export interface Resume {
  id: number;
  candidateName: string | null;
  source: Source;
  status: ResumeStatus;
  createdAt: string;
  resumeText?: string;
}
export interface CriterionResult {
  criterionId: number;
  status: CriterionStatus;
  explanation: string;
  quote?: string | null;
}
export interface CheckResult {
  resumeId: number;
  candidateName: string;
  status: 'QUEUED' | 'RUNNING' | 'COMPLETED' | 'FAILED';
  rank: number | null;
  matchedCount: number;
  insufficientDataCount: number;
  notMatchedCount: number;
  accepted: boolean;
  errorCode?: string;
  criterionResults: CriterionResult[];
}
export interface Check {
  id: number;
  vacancyId: number;
  vacancyName: string;
  status: CheckStatus;
  createdAt: string;
  resumeCount: number;
  criteriaCount: number;
  progress: { total: number; completed: number; failed: number };
  criteria: Criterion[];
  results: CheckResult[];
}
export interface AcceptedCandidate {
  resumeId: number;
  candidateName: string;
  vacancyId: number;
  vacancyName: string;
  acceptedAt: string;
}
export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
}
export interface ApiError extends Error {
  code?: string;
  fieldErrors?: Record<string, string>;
}
