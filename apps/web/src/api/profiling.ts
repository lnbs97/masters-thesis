import { apiFetch } from './client';
import type { CategorySliderValue, SwipeType } from './types';

// The backend requires exactly one value per PoiCategory (all 8) or returns 500.
export function saveSliderValues(sliderValues: CategorySliderValue[]): Promise<void> {
  return apiFetch<void>('/api/slider-values', { method: 'POST', body: { sliderValues } });
}

export function saveSwipe(poiId: string, type: SwipeType): Promise<void> {
  return apiFetch<void>('/api/swipes', { method: 'POST', body: { poiId, type } });
}
