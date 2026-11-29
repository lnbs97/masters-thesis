import { CATEGORY_LABELS } from '../study/categoryLabels';
import type { BlockType, PoiCategory, QuestionnaireItem, StudyStep, TransportMode } from '../api/types';
import { blockNumber, phase } from '../study/steps';

export { CATEGORY_LABELS };

export const BLOCK_LABELS: Record<BlockType, string> = {
  BASELINE: 'Baseline',
  SLIDER: 'Slider',
  SWIPE: 'Swipe',
};

export const BLOCK_COLORS: Record<BlockType, string> = {
  BASELINE: 'gray',
  SLIDER: 'teal',
  SWIPE: 'grape',
};

// Short names for the 7 ResQue items (full wording: QuestionnaireScreen).
export const ITEM_LABELS: Record<QuestionnaireItem, string> = {
  MATCHES_INTERESTS: 'Passt zu Interessen',
  NOVELTY: 'Neuheit',
  TRUST: 'Vertrauen',
  INTERACTION_ADEQUACY: 'Interaktion',
  PERCEIVED_CONTROL: 'Kontrolle',
  SATISFACTION: 'Zufriedenheit',
  BEHAVIORAL_INTENTION: 'Nutzungsabsicht',
};

export const TRANSPORT_LABELS: Record<TransportMode, string> = {
  FOOT: 'Zu Fuß',
  BICYCLE: 'Fahrrad',
  CAR: 'Auto',
};

export const TRAVEL_VERBS: Record<TransportMode, string> = {
  FOOT: 'gehen',
  BICYCLE: 'Rad fahren',
  CAR: 'fahren',
};

// Okabe-Ito based, distinguishable for common colour-vision deficiencies.
export const CATEGORY_COLORS: Record<PoiCategory, string> = {
  NATURE: '#009E73',
  ART: '#CC79A7',
  HISTORY: '#D55E00',
  ARCHITECTURE: '#0072B2',
  RELIGION: '#F0E442',
  LEISURE: '#56B4E9',
  GASTRONOMY: '#E69F00',
  URBAN_LIFE: '#8A8A8A',
};

const PHASE_LABELS = {
  PERSONALIZATION: 'Personalisierung',
  ROUTE: 'Route',
  QUESTIONNAIRE: 'Fragebogen',
} as const;

export function stepLabel(step: StudyStep): string {
  const block = blockNumber(step);
  const stepPhase = phase(step);
  if (block !== null && stepPhase in PHASE_LABELS) {
    return `Block ${block} · ${PHASE_LABELS[stepPhase as keyof typeof PHASE_LABELS]}`;
  }
  if (step === 'WELCOME') return 'Willkommen';
  if (step === 'FINAL_COMPARISON') return 'Abschlussvergleich';
  return 'Abgeschlossen';
}

export function shortId(id: string): string {
  return id.slice(0, 8);
}

export function formatDateTime(iso: string | null): string {
  if (!iso) return '–';
  const date = new Date(iso);
  return Number.isNaN(date.getTime())
    ? '–'
    : date.toLocaleString('de-DE', { dateStyle: 'short', timeStyle: 'short' });
}

export function formatDuration(seconds: number | null): string {
  if (seconds === null) return '–';
  const minutes = Math.floor(seconds / 60);
  return `${minutes}:${String(seconds % 60).padStart(2, '0')} min`;
}

export function formatGenerationTime(millis: number): string {
  const seconds = (millis / 1000).toLocaleString('de-DE', {
    minimumFractionDigits: 1,
    maximumFractionDigits: 1,
  });
  return `${seconds} s`;
}
