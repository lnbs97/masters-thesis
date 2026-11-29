import type { TraceCandidate } from '../api/adminTypes';

export type TraceStage = 'CANDIDATES' | 'RANKING' | 'MMR' | 'ROUTE';

export const TRACE_STAGES: { value: TraceStage; label: string }[] = [
  { value: 'CANDIDATES', label: '1 · Kandidaten' },
  { value: 'RANKING', label: '2 · Ranking' },
  { value: 'MMR', label: '3 · MMR-Auswahl' },
  { value: 'ROUTE', label: '4 · Route' },
];

export interface CandidateStyle {
  color: string;
  radius: number;
  opacity: number;
}

const NEUTRAL = '#6c757d';
const SELECTED = '#1c7ed6';
const MUTED = '#adb5bd';

// Light to dark blue; the low end stays visible on the light basemap thanks to
// the dark circle stroke.
const RAMP_LOW = [198, 219, 239] as const;
const RAMP_HIGH = [8, 48, 107] as const;

function ramp(t: number): string {
  const channel = (i: number) => Math.round(RAMP_LOW[i] + (RAMP_HIGH[i] - RAMP_LOW[i]) * t);
  return `rgb(${channel(0)}, ${channel(1)}, ${channel(2)})`;
}

/** Min-max normalisation to 0..1; all-equal scores map to 1 (as the backend does). */
export function normalizedScores(candidates: readonly TraceCandidate[]): number[] {
  if (candidates.length === 0) return [];
  const scores = candidates.map((candidate) => candidate.score);
  const min = Math.min(...scores);
  const max = Math.max(...scores);
  return scores.map((score) => (max === min ? 1 : (score - min) / (max - min)));
}

/**
 * How one candidate is drawn at a stage. Stage 1 shows the candidate pool as it
 * is, 2 colours it by score, 3 separates MMR-selected from discarded, and 4
 * fades everything the route does not visit (visited stops are drawn as numbered
 * markers on top).
 */
export function candidateStyle(
  stage: TraceStage,
  candidate: TraceCandidate,
  normalizedScore: number,
): CandidateStyle {
  switch (stage) {
    case 'CANDIDATES':
      return { color: NEUTRAL, radius: 5, opacity: 0.85 };
    case 'RANKING':
      return { color: ramp(normalizedScore), radius: 6, opacity: 1 };
    case 'MMR':
      return candidate.mmrOrder !== null
        ? { color: SELECTED, radius: 7, opacity: 1 }
        : { color: MUTED, radius: 4, opacity: 0.6 };
    case 'ROUTE':
      if (candidate.visitOrder !== null) return { color: SELECTED, radius: 8, opacity: 1 };
      return candidate.mmrOrder !== null
        ? { color: '#74c0fc', radius: 5, opacity: 0.8 }
        : { color: '#ced4da', radius: 3, opacity: 0.4 };
  }
}

export function candidatesFeatureCollection(
  stage: TraceStage,
  candidates: readonly TraceCandidate[],
) {
  const normalized = normalizedScores(candidates);
  return {
    type: 'FeatureCollection' as const,
    features: candidates.map((candidate, index) => ({
      type: 'Feature' as const,
      properties: { id: candidate.poiId, ...candidateStyle(stage, candidate, normalized[index]) },
      geometry: {
        type: 'Point' as const,
        coordinates: [candidate.longitude, candidate.latitude],
      },
    })),
  };
}

/** MMR-discarded candidates with the highest score first: the ones MMR "cost" the most. */
export function topDiscarded(candidates: readonly TraceCandidate[], limit: number): TraceCandidate[] {
  return candidates
    .filter((candidate) => candidate.mmrOrder === null)
    .sort((a, b) => a.rank - b.rank)
    .slice(0, limit);
}

export function selectedCount(candidates: readonly TraceCandidate[]): number {
  return candidates.filter((candidate) => candidate.mmrOrder !== null).length;
}

export function visitedInOrder(candidates: readonly TraceCandidate[]): TraceCandidate[] {
  return candidates
    .filter((candidate) => candidate.visitOrder !== null)
    .sort((a, b) => (a.visitOrder as number) - (b.visitOrder as number));
}

/**
 * The line from an MMR-discarded candidate to the selected POI it is most similar
 * to, plus the two endpoints; null if the candidate has no (resolvable) neighbour.
 */
export function focusFeatures(
  candidate: TraceCandidate,
  all: readonly TraceCandidate[],
) {
  const nearest = all.find((other) => other.poiId === candidate.nearestSelectedPoiId);
  if (!nearest) return null;
  const from: [number, number] = [candidate.longitude, candidate.latitude];
  const to: [number, number] = [nearest.longitude, nearest.latitude];
  return {
    line: {
      type: 'Feature' as const,
      properties: {},
      geometry: { type: 'LineString' as const, coordinates: [from, to] },
    },
    points: {
      type: 'FeatureCollection' as const,
      features: [from, to].map((coordinates) => ({
        type: 'Feature' as const,
        properties: {},
        geometry: { type: 'Point' as const, coordinates },
      })),
    },
  };
}
