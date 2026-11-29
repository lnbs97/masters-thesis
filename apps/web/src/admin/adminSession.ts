import { useSyncExternalStore } from 'react';

// The admin secret lives in module memory only - never localStorage - so it
// disappears with the tab and cannot leak through persisted browser state.
let secret: string | null = null;
const listeners = new Set<() => void>();

export function getAdminSecret(): string | null {
  return secret;
}

export function setAdminSecret(value: string | null): void {
  secret = value;
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function useAdminSecret(): string | null {
  return useSyncExternalStore(subscribe, getAdminSecret);
}
