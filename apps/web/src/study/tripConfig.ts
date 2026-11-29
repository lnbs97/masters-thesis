import type { GenerateRouteResponse, TransportMode, TripConfiguration } from '../api/types';

const TRIP_CONFIG_KEY = 'swipesight.tripConfig';
const ROUTE_KEY_PREFIX = 'swipesight.route.block';

const TRANSPORT_MODES: TransportMode[] = ['FOOT', 'BICYCLE', 'CAR'];

function isTripConfiguration(value: unknown): value is TripConfiguration {
  if (!value || typeof value !== 'object') return false;
  const c = value as Record<string, unknown>;
  return (
    typeof c.latitude === 'number' &&
    typeof c.longitude === 'number' &&
    typeof c.radiusMeters === 'number' &&
    typeof c.durationMinutes === 'number' &&
    typeof c.transportMode === 'string' &&
    TRANSPORT_MODES.includes(c.transportMode as TransportMode)
  );
}

// Trip config is captured once on the Welcome screen and reused for all blocks.
// sessionStorage keeps it across reloads but not across a tab close - the same
// lifetime as the study session itself.
export function loadTripConfig(): TripConfiguration | null {
  try {
    const raw = sessionStorage.getItem(TRIP_CONFIG_KEY);
    if (!raw) return null;
    const parsed: unknown = JSON.parse(raw);
    return isTripConfiguration(parsed) ? parsed : null;
  } catch {
    return null;
  }
}

export function saveTripConfig(config: TripConfiguration): void {
  try {
    sessionStorage.setItem(TRIP_CONFIG_KEY, JSON.stringify(config));
  } catch {
    // storage unavailable (private mode etc.) - the study can still proceed in-memory
  }
}

// Generated routes are cached per block so a reload on the Route screen shows the
// same route the participant is about to discuss, rather than a fresh solve.
export function loadCachedRoute(blockNumber: number): GenerateRouteResponse | null {
  try {
    const raw = sessionStorage.getItem(`${ROUTE_KEY_PREFIX}${blockNumber}`);
    return raw ? (JSON.parse(raw) as GenerateRouteResponse) : null;
  } catch {
    return null;
  }
}

export function saveCachedRoute(blockNumber: number, route: GenerateRouteResponse): void {
  try {
    sessionStorage.setItem(`${ROUTE_KEY_PREFIX}${blockNumber}`, JSON.stringify(route));
  } catch {
    // ignore
  }
}

export function loadAllCachedRoutes(): (GenerateRouteResponse | null)[] {
  return [1, 2, 3].map(loadCachedRoute);
}
