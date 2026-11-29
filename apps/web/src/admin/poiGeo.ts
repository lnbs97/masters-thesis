import type { ExpressionSpecification } from 'maplibre-gl';
import type { PoiMarker } from '../api/adminTypes';
import { POI_CATEGORIES } from '../api/types';
import { CATEGORY_COLORS } from './labels';

// ['match', ['get', 'category'], 'NATURE', '#...', ..., fallback]
export const CATEGORY_COLOR_EXPRESSION = [
  'match',
  ['get', 'category'],
  ...POI_CATEGORIES.flatMap((category) => [category, CATEGORY_COLORS[category]]),
  '#8A8A8A',
] as unknown as ExpressionSpecification;

export function toFeatureCollection(pois: readonly PoiMarker[]) {
  return {
    type: 'FeatureCollection' as const,
    features: pois.map((poi) => ({
      type: 'Feature' as const,
      properties: { id: poi.id, name: poi.displayName, category: poi.category },
      geometry: { type: 'Point' as const, coordinates: [poi.longitude, poi.latitude] },
    })),
  };
}
