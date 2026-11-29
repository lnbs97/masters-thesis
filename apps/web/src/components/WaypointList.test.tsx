import { beforeEach, describe, expect, it } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MantineProvider } from '@mantine/core';
import { WaypointList } from './WaypointList';

const waypoint = {
  name: 'Rheinturm',
  photo: 'https://example.org/rheinturm.jpg',
  description: null,
  latitude: 51.218,
  longitude: 6.762,
  estimatedArrival: '2026-11-12T10:00:00Z',
  visitDurationMinutes: 30,
};

function renderList() {
  return render(
    <MantineProvider>
      <WaypointList waypoints={[waypoint]} />
    </MantineProvider>,
  );
}

describe('WaypointList photo lightbox', () => {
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

  it('opens the enlarged photo on click and closes it with the X', async () => {
    renderList();
    expect(screen.queryByAltText('Rheinturm')).toBeNull();

    await userEvent.click(screen.getByLabelText('Bild von Rheinturm vergrößern'));
    expect(await screen.findByAltText('Rheinturm')).toBeInTheDocument();

    await userEvent.click(screen.getByLabelText('Bild schließen'));
    await waitFor(() => expect(screen.queryByAltText('Rheinturm')).toBeNull());
  });

  it('closes the enlarged photo with Escape', async () => {
    renderList();
    await userEvent.click(screen.getByLabelText('Bild von Rheinturm vergrößern'));
    expect(await screen.findByAltText('Rheinturm')).toBeInTheDocument();

    await userEvent.keyboard('{Escape}');
    await waitFor(() => expect(screen.queryByAltText('Rheinturm')).toBeNull());
  });
});
