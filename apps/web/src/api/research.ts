import { apiFetch } from './client';
import type { ProgressResponse, QuestionnaireItemAnswer, RedeemResponse, StudyStep } from './types';

export function redeemInvite(token: string): Promise<RedeemResponse> {
  return apiFetch<RedeemResponse>(`/invite/${encodeURIComponent(token)}`, { method: 'POST' });
}

export function getProgress(): Promise<ProgressResponse> {
  return apiFetch<ProgressResponse>('/api/research/progress');
}

// routeId is passed when completing a route step, so the backend can link the
// just-shown route to that study block (see useBlockRoute / RouteScreen).
export function advance(completedStep: StudyStep, routeId?: string): Promise<ProgressResponse> {
  return apiFetch<ProgressResponse>('/api/research/progress/advance', {
    method: 'POST',
    body: { completedStep, routeId },
  });
}

// Saves/replaces the 7-item post-phase questionnaire for whichever block the
// participant is currently on.
export function saveQuestionnaireResponse(answers: QuestionnaireItemAnswer[]): Promise<void> {
  return apiFetch<void>('/api/research/questionnaire', { method: 'POST', body: { answers } });
}
