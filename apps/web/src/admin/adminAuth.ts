import { ApiError } from '../api/types';
import { setAdminSecret } from './adminSession';

// A 403 on an admin request means the secret is no longer (or never was) valid:
// drop it so the layout falls back to the login form.
export function clearAdminSecretIfRejected(error: unknown): void {
  if (error instanceof ApiError && error.status === 403) setAdminSecret(null);
}
