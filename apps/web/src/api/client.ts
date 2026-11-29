import { API_URL } from '../config';
import { ApiError } from './types';

interface RequestOptions {
  method?: 'GET' | 'POST';
  body?: unknown;
  headers?: Record<string, string>;
}

// Single entry point for backend calls. Always sends the session cookie
// (credentials: 'include'); the backend CORS config allows exactly this origin.
export async function apiFetch<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { method = 'GET', body, headers } = options;

  const response = await fetch(`${API_URL}${path}`, {
    method,
    credentials: 'include',
    headers: body === undefined ? headers : { 'Content-Type': 'application/json', ...headers },
    body: body === undefined ? undefined : JSON.stringify(body),
  });

  if (!response.ok) {
    throw await toApiError(response);
  }

  if (response.status === 204) {
    return undefined as T;
  }
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

async function toApiError(response: Response): Promise<ApiError> {
  let code: string | undefined;
  let message = response.statusText || `Anfrage fehlgeschlagen (${response.status})`;
  try {
    const payload = await response.clone().json();
    if (payload && typeof payload === 'object') {
      if (typeof payload.error === 'string') code = payload.error;
      if (typeof payload.message === 'string' && payload.message) message = payload.message;
    }
  } catch {
    // non-JSON body: keep the status-based defaults
  }
  return new ApiError(response.status, code, message);
}
