import type { QueryClient } from '@tanstack/react-query';

const STORAGE_PREFIX = 'swipesight.';

// Redeeming an invite starts a fresh participant on the same session cookie, so
// every client-side cache scoped to "the current run" (trip config, per-block
// routes, POI deck, progress) must be dropped - otherwise a second run in the
// same tab replays the first run's cached routes.
export function resetStudyState(queryClient: QueryClient): void {
  try {
    const staleKeys: string[] = [];
    for (let i = 0; i < sessionStorage.length; i += 1) {
      const key = sessionStorage.key(i);
      if (key?.startsWith(STORAGE_PREFIX)) staleKeys.push(key);
    }
    staleKeys.forEach((key) => sessionStorage.removeItem(key));
  } catch {
    // sessionStorage unavailable - nothing to clear
  }

  // Prefix match: removes ['route', 1], ['pois', lat, lon, r], etc.
  queryClient.removeQueries({ queryKey: ['progress'] });
  queryClient.removeQueries({ queryKey: ['route'] });
  queryClient.removeQueries({ queryKey: ['pois'] });
}
