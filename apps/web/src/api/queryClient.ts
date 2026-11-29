import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query';
import { ApiError } from './types';

type Listener = () => void;
const unauthorizedListeners = new Set<Listener>();

// Lets React (which owns the router) react to a dead session detected inside a
// TanStack Query cache callback, which runs outside the component tree.
export function onUnauthorized(listener: Listener): () => void {
  unauthorizedListeners.add(listener);
  return () => {
    unauthorizedListeners.delete(listener);
  };
}

function handleError(error: unknown): void {
  if (!(error instanceof ApiError) || error.status !== 401) return;
  // Don't bounce the pages that legitimately have no session yet.
  const path = window.location.pathname;
  if (path === '/' || path === '/ended') return;
  unauthorizedListeners.forEach((listener) => listener());
}

export function createQueryClient(): QueryClient {
  return new QueryClient({
    queryCache: new QueryCache({ onError: handleError }),
    mutationCache: new MutationCache({ onError: handleError }),
    defaultOptions: {
      queries: { retry: false, refetchOnWindowFocus: false, staleTime: 5_000 },
      mutations: { retry: false },
    },
  });
}
