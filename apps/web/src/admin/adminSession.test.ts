import { afterEach, describe, expect, it } from 'vitest';
import { getAdminSecret, setAdminSecret } from './adminSession';

describe('adminSession', () => {
  afterEach(() => setAdminSecret(null));

  it('keeps the secret in memory only', () => {
    setAdminSecret('s3cret');
    expect(getAdminSecret()).toBe('s3cret');
    expect(window.localStorage.length).toBe(0);
    expect(window.sessionStorage.length).toBe(0);
  });

  it('forgets the secret on logout', () => {
    setAdminSecret('s3cret');
    setAdminSecret(null);
    expect(getAdminSecret()).toBeNull();
  });
});
