import { describe, expect, it } from 'vitest';
import type { TraceCandidate } from '../api/adminTypes';
import {
  candidateStyle,
  candidatesFeatureCollection,
  focusFeatures,
  normalizedScores,
  selectedCount,
  topDiscarded,
  visitedInOrder,
} from './traceStages';

function candidate(overrides: Partial<TraceCandidate> & { rank: number }): TraceCandidate {
  return {
    poiId: `Q${overrides.rank}`,
    name: `POI ${overrides.rank}`,
    category: 'ART',
    latitude: 51.2,
    longitude: 6.8,
    score: 1 - overrides.rank / 10,
    mmrOrder: null,
    visitOrder: null,
    nearestSelectedPoiId: null,
    nearestSelectedName: null,
    nearestSelectedSimilarity: null,
    ...overrides,
  };
}

const candidates = [
  candidate({ rank: 1, mmrOrder: 1, visitOrder: 2 }),
  candidate({ rank: 2, nearestSelectedPoiId: 'Q1', nearestSelectedSimilarity: 0.93 }),
  candidate({ rank: 3, mmrOrder: 2, visitOrder: 1 }),
  candidate({ rank: 4, mmrOrder: 3 }),
  candidate({ rank: 5 }),
];

describe('normalizedScores', () => {
  it('maps the lowest score to 0 and the highest to 1', () => {
    const normalized = normalizedScores(candidates);
    expect(normalized[0]).toBe(1);
    expect(normalized[4]).toBe(0);
  });

  it('maps equal scores to 1 and an empty list to nothing', () => {
    expect(normalizedScores([candidate({ rank: 1, score: 0.5 }), candidate({ rank: 2, score: 0.5 })])).toEqual([1, 1]);
    expect(normalizedScores([])).toEqual([]);
  });
});

describe('candidateStyle', () => {
  it('separates MMR-selected from discarded candidates at stage 3', () => {
    const selected = candidateStyle('MMR', candidates[0], 1);
    const discarded = candidateStyle('MMR', candidates[1], 0.8);
    expect(selected.color).not.toBe(discarded.color);
    expect(selected.radius).toBeGreaterThan(discarded.radius);
  });

  it('highlights visited stops and fades the rest at stage 4', () => {
    const visited = candidateStyle('ROUTE', candidates[0], 1);
    const selectedOnly = candidateStyle('ROUTE', candidates[3], 0.4);
    const discarded = candidateStyle('ROUTE', candidates[4], 0);
    expect(visited.opacity).toBeGreaterThan(selectedOnly.opacity);
    expect(selectedOnly.opacity).toBeGreaterThan(discarded.opacity);
  });
});

describe('candidatesFeatureCollection', () => {
  it('emits one [lng, lat] point per candidate carrying its style', () => {
    const { features } = candidatesFeatureCollection('RANKING', candidates);
    expect(features).toHaveLength(5);
    expect(features[0].geometry.coordinates).toEqual([6.8, 51.2]);
    expect(features[0].properties).toMatchObject({ id: 'Q1', radius: 6, opacity: 1 });
  });
});

describe('derived lists', () => {
  it('lists discarded candidates best-ranked first, limited', () => {
    expect(topDiscarded(candidates, 1).map((c) => c.rank)).toEqual([2]);
    expect(topDiscarded(candidates, 10).map((c) => c.rank)).toEqual([2, 5]);
  });

  it('counts the MMR selection', () => {
    expect(selectedCount(candidates)).toBe(3);
  });

  it('orders visited stops by their route position, not their rank', () => {
    expect(visitedInOrder(candidates).map((c) => c.rank)).toEqual([3, 1]);
  });
});

describe('focusFeatures', () => {
  const all = [
    candidate({ rank: 1, mmrOrder: 1, latitude: 51.3, longitude: 6.9 }),
    candidate({ rank: 2, nearestSelectedPoiId: 'Q1', latitude: 51.2, longitude: 6.8 }),
  ];

  it('connects a discarded candidate to its nearest selected POI as [lng, lat]', () => {
    const focus = focusFeatures(all[1], all);
    expect(focus?.line.geometry.coordinates).toEqual([
      [6.8, 51.2],
      [6.9, 51.3],
    ]);
    expect(focus?.points.features).toHaveLength(2);
  });

  it('is null without a resolvable neighbour', () => {
    expect(focusFeatures(all[0], all)).toBeNull();
    expect(focusFeatures({ ...all[1], nearestSelectedPoiId: 'Q-gone' }, all)).toBeNull();
  });
});
