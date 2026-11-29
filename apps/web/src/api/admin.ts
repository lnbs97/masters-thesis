import { clearAdminSecretIfRejected } from '../admin/adminAuth';
import { apiFetch } from './client';
import type {
  ParticipantDetail,
  ParticipantSummary,
  PoiDetail,
  PoiMarker,
  RouteTrace,
} from './adminTypes';

const SECRET_HEADER = 'X-Admin-Secret';

async function adminFetch<T>(path: string, secret: string): Promise<T> {
  try {
    return await apiFetch<T>(path, { headers: { [SECRET_HEADER]: secret } });
  } catch (error) {
    clearAdminSecretIfRejected(error);
    throw error;
  }
}

// Used by the login form: a 403 from any admin endpoint means the secret is wrong.
export function verifyAdminSecret(secret: string): Promise<ParticipantSummary[]> {
  return apiFetch<ParticipantSummary[]>('/admin/api/participants', {
    headers: { [SECRET_HEADER]: secret },
  });
}

export const getParticipants = (secret: string) =>
  adminFetch<ParticipantSummary[]>('/admin/api/participants', secret);

export const getParticipant = (secret: string, id: string) =>
  adminFetch<ParticipantDetail>(`/admin/api/participants/${encodeURIComponent(id)}`, secret);

export const getPois = (secret: string) => adminFetch<PoiMarker[]>('/admin/api/pois', secret);

export const getPoi = (secret: string, id: string) =>
  adminFetch<PoiDetail>(`/admin/api/pois/${encodeURIComponent(id)}`, secret);

export const getRouteTrace = (secret: string, routeId: string) =>
  adminFetch<RouteTrace>(`/admin/api/routes/${encodeURIComponent(routeId)}/trace`, secret);
