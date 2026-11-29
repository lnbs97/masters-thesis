import { describe, expect, it } from 'vitest';
import type { PoiMarker } from '../api/adminTypes';
import { toFeatureCollection } from './poiGeo';

const poi: PoiMarker = {
  id: 'Q1',
  displayName: 'Rheinturm',
  category: 'ARCHITECTURE',
  latitude: 51.2185,
  longitude: 6.7396,
  popularityScore: 0.8,
  visitDurationMinutes: 30,
};

describe('toFeatureCollection', () => {
  it('emits GeoJSON points in [lng, lat] order with the category as property', () => {
    const [feature] = toFeatureCollection([poi]).features;
    expect(feature.geometry.coordinates).toEqual([6.7396, 51.2185]);
    expect(feature.properties).toEqual({ id: 'Q1', name: 'Rheinturm', category: 'ARCHITECTURE' });
  });

  it('is empty for no POIs', () => {
    expect(toFeatureCollection([]).features).toEqual([]);
  });
});
