import type { TripConfiguration } from './api/types';

export const API_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080';

export const MAP_STYLE_URL =
  import.meta.env.VITE_MAP_STYLE_URL ?? 'https://tiles.openfreemap.org/styles/liberty';

// Starting point of the trip-config form (participant can move it). Düsseldorf
// Hauptbahnhof, matching the backend's example requests.
export const DEFAULT_TRIP_CONFIG: TripConfiguration = {
  latitude: 51.22,
  longitude: 6.7943,
  radiusMeters: 5000,
  transportMode: 'FOOT',
  durationMinutes: 240,
};
