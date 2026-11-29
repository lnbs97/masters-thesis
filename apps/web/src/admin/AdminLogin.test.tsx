import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AdminLogin } from './AdminLogin';
import { getAdminSecret, setAdminSecret } from './adminSession';

function renderLogin() {
  return render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { mutations: { retry: false } } })}>
        <AdminLogin />
      </QueryClientProvider>
    </MantineProvider>,
  );
}

function respond(status: number, body: unknown) {
  return vi.fn().mockResolvedValue(
    new Response(JSON.stringify(body), {
      status,
      headers: { 'Content-Type': 'application/json' },
    }),
  );
}

describe('AdminLogin', () => {
  beforeEach(() => {
    // Mantine needs matchMedia, which jsdom lacks.
    window.matchMedia ??= ((query: string) => ({
      matches: false,
      media: query,
      addEventListener: () => {},
      removeEventListener: () => {},
      addListener: () => {},
      removeListener: () => {},
      onchange: null,
      dispatchEvent: () => false,
    })) as unknown as typeof window.matchMedia;
  });

  afterEach(() => {
    setAdminSecret(null);
    vi.unstubAllGlobals();
  });

  it('keeps the secret and sends it as X-Admin-Secret when the server accepts it', async () => {
    const fetchMock = respond(200, []);
    vi.stubGlobal('fetch', fetchMock);
    renderLogin();

    await userEvent.type(screen.getByLabelText('Admin-Secret'), 'right');
    await userEvent.click(screen.getByRole('button', { name: 'Anmelden' }));

    await waitFor(() => expect(getAdminSecret()).toBe('right'));
    const [url, init] = fetchMock.mock.calls[0];
    expect(String(url)).toContain('/admin/api/participants');
    expect(init.headers['X-Admin-Secret']).toBe('right');
  });

  it('rejects a wrong secret and does not keep it', async () => {
    vi.stubGlobal('fetch', respond(403, { error: 'FORBIDDEN', message: 'Invalid admin secret.' }));
    renderLogin();

    await userEvent.type(screen.getByLabelText('Admin-Secret'), 'wrong');
    await userEvent.click(screen.getByRole('button', { name: 'Anmelden' }));

    expect(await screen.findByText('Das Secret ist ungültig.')).toBeInTheDocument();
    expect(getAdminSecret()).toBeNull();
  });
});
