import { apiFetch } from './client';
import type { GenerateRouteResponse, ProfileType, TripConfiguration } from './types';

export function generateRoute(
  profileType: ProfileType,
  tripConfiguration: TripConfiguration,
): Promise<GenerateRouteResponse> {
  return apiFetch<GenerateRouteResponse>('/api/trips', {
    method: 'POST',
    body: { profileType, tripConfiguration },
  });
}
