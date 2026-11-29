import { useQuery } from '@tanstack/react-query';
import { generateRoute } from '../api/trips';
import type { ProgressResponse, TransportMode } from '../api/types';
import { DEFAULT_TRIP_CONFIG } from '../config';
import { blockNumber, blockTypeFor, profileTypeFor } from './steps';
import { loadCachedRoute, loadTripConfig, saveCachedRoute } from './tripConfig';

export const TRAVEL_VERB: Record<TransportMode, string> = {
  FOOT: 'gehen',
  BICYCLE: 'Rad fahren',
  CAR: 'fahren',
};

// Shared by RouteScreen and QuestionnaireScreen - both need the same block's
// route, and the shared query key means the questionnaire screen gets it
// straight from cache rather than reloading it.
export function useBlockRoute(progress: ProgressResponse) {
  const tripConfig = loadTripConfig() ?? DEFAULT_TRIP_CONFIG;
  const n = blockNumber(progress.currentStep) ?? 1;
  const blockType = blockTypeFor(progress.currentStep) ?? 'BASELINE';
  const profileType = profileTypeFor(blockType);

  const routeQuery = useQuery({
    queryKey: ['route', n],
    // Reuse the route already shown for this block so a reload doesn't re-solve.
    queryFn: async () => {
      const cached = loadCachedRoute(n);
      if (cached) return cached;
      const route = await generateRoute(profileType, tripConfig);
      saveCachedRoute(n, route);
      return route;
    },
    staleTime: Infinity,
    gcTime: Infinity,
    retry: false,
  });

  return { tripConfig, n, blockType, travelVerb: TRAVEL_VERB[tripConfig.transportMode], routeQuery };
}
