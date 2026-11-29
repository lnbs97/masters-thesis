import polyline from '@mapbox/polyline';
import type { LegResponse, WaypointResponse } from '../api/types';

/** [lng, lat] — GeoJSON / MapLibre order (the API gives lat/lng separately). */
export type LngLat = [number, number];

// OSRM returns precision-5 encoded polylines (geometries=polyline).
export function decodeLeg(geometry: string | null | undefined): LngLat[] {
  if (!geometry) return [];
  return polyline.decode(geometry, 5).map(([lat, lng]) => [lng, lat] as LngLat);
}

export function decodeLegs(legs: readonly LegResponse[]): LngLat[][] {
  return legs.map((leg) => decodeLeg(leg.geometry)).filter((line) => line.length > 0);
}

export interface Bounds {
  min: LngLat;
  max: LngLat;
}

export function boundsOf(points: readonly LngLat[]): Bounds | null {
  if (points.length === 0) return null;
  let [minLng, minLat] = points[0];
  let [maxLng, maxLat] = points[0];
  for (const [lng, lat] of points) {
    if (lng < minLng) minLng = lng;
    if (lat < minLat) minLat = lat;
    if (lng > maxLng) maxLng = lng;
    if (lat > maxLat) maxLat = lat;
  }
  return { min: [minLng, minLat], max: [maxLng, maxLat] };
}

export function haversineMeters(a: LngLat, b: LngLat): number {
  const R = 6_371_000;
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const dLat = toRad(b[1] - a[1]);
  const dLng = toRad(b[0] - a[0]);
  const lat1 = toRad(a[1]);
  const lat2 = toRad(b[1]);
  const h =
    Math.sin(dLat / 2) ** 2 + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(h));
}

export function routeBounds(
  legs: readonly LegResponse[],
  waypoints: readonly WaypointResponse[],
  extra: readonly LngLat[] = [],
): Bounds | null {
  const points: LngLat[] = [
    ...decodeLegs(legs).flat(),
    ...waypoints.map((w) => [w.longitude, w.latitude] as LngLat),
    ...extra,
  ];
  return boundsOf(points);
}
