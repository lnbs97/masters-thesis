import type { BlockType, ProfileType, StudyStep } from '../api/types';

export type StudyPhase =
  | 'WELCOME'
  | 'PERSONALIZATION'
  | 'ROUTE'
  | 'QUESTIONNAIRE'
  | 'COMPARISON'
  | 'FINISHED';

export type ScreenKind =
  | 'welcome'
  | 'slider'
  | 'swipe'
  | 'route'
  | 'questionnaire'
  | 'comparison'
  | 'finished';

/**
 * Every participant walks through the blocks in this fixed order. Mirrors
 * BlockOrderAssignment on the backend; the order is not sent by the API.
 */
export const BLOCK_ORDER = ['BASELINE', 'SWIPE', 'SLIDER'] as const satisfies readonly BlockType[];

const BLOCK_STEP = /^BLOCK_(\d)_(PERSONALIZATION|ROUTE|QUESTIONNAIRE)$/;

/** 1 | 2 | 3 for a block step, null for WELCOME / FINAL_COMPARISON / FINISHED. */
export function blockNumber(step: StudyStep): 1 | 2 | 3 | null {
  const match = BLOCK_STEP.exec(step);
  return match ? (Number(match[1]) as 1 | 2 | 3) : null;
}

export function phase(step: StudyStep): StudyPhase {
  const match = BLOCK_STEP.exec(step);
  if (match) return match[2] as StudyPhase;
  if (step === 'WELCOME') return 'WELCOME';
  if (step === 'FINAL_COMPARISON') return 'COMPARISON';
  return 'FINISHED';
}

/** The block type sitting in this step's position of the fixed order. */
export function blockTypeFor(step: StudyStep): BlockType | null {
  const n = blockNumber(step);
  return n === null ? null : (BLOCK_ORDER[n - 1] ?? null);
}

export function profileTypeFor(blockType: BlockType): ProfileType {
  return blockType; // BlockType and ProfileType share BASELINE / SLIDER / SWIPE
}

export function screenFor(step: StudyStep): ScreenKind {
  switch (phase(step)) {
    case 'WELCOME':
      return 'welcome';
    case 'ROUTE':
      return 'route';
    case 'QUESTIONNAIRE':
      return 'questionnaire';
    case 'COMPARISON':
      return 'comparison';
    case 'FINISHED':
      return 'finished';
    case 'PERSONALIZATION': {
      const blockType = blockTypeFor(step);
      // BASELINE has no personalization step server-side; treat a stray one as
      // a no-op the gate will auto-advance past.
      return blockType === 'SWIPE' ? 'swipe' : blockType === 'SLIDER' ? 'slider' : 'route';
    }
  }
}

// Mirrors Participant.stepSequence() on the backend: WELCOME, then per block
// PERSONALIZATION (omitted for BASELINE), ROUTE, QUESTIONNAIRE; then the
// comparison and FINISHED. Used only for the progress bar fraction.
export function fullStepSequence(): StudyStep[] {
  const sequence: StudyStep[] = ['WELCOME'];
  BLOCK_ORDER.forEach((blockType, index) => {
    const n = index + 1;
    if (blockType !== 'BASELINE') sequence.push(`BLOCK_${n}_PERSONALIZATION` as StudyStep);
    sequence.push(`BLOCK_${n}_ROUTE` as StudyStep, `BLOCK_${n}_QUESTIONNAIRE` as StudyStep);
  });
  sequence.push('FINAL_COMPARISON', 'FINISHED');
  return sequence;
}

const BLOCK_LABEL: Record<StudyPhase, string> = {
  WELCOME: 'Willkommen',
  PERSONALIZATION: 'Personalisierung',
  ROUTE: 'Route',
  QUESTIONNAIRE: 'Fragebogen',
  COMPARISON: 'Vergleich',
  FINISHED: 'Fertig',
};

export function stepHeadline(step: StudyStep): string {
  const n = blockNumber(step);
  const label = BLOCK_LABEL[phase(step)];
  return n === null ? label : `Block ${n} von 3 · ${label}`;
}
