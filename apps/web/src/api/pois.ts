import { apiFetch } from './client';
import type { PoiSummary } from './types';

export function getNearbyPois(
  lat: number,
  lon: number,
  radiusMeters: number,
): Promise<PoiSummary[]> {
  const params = new URLSearchParams({
    lat: String(lat),
    lon: String(lon),
    radiusMeters: String(radiusMeters),
  });
  return apiFetch<PoiSummary[]>(`/api/pois?${params.toString()}`);
}

// Deterministic, diversified deck (same for every participant), in swipe order.
export function getSwipeDeck(
  lat: number,
  lon: number,
  radiusMeters: number,
): Promise<PoiSummary[]> {
  const params = new URLSearchParams({
    lat: String(lat),
    lon: String(lon),
    radiusMeters: String(radiusMeters),
  });
  return apiFetch<PoiSummary[]>(`/api/pois/swipe-deck?${params.toString()}`);
}
