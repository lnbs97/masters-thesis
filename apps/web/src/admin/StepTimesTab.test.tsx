import { beforeEach, describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MantineProvider } from '@mantine/core';
import { StepTimesTab } from './StepTimesTab';

function renderTab(steps: Parameters<typeof StepTimesTab>[0]['steps']) {
  return render(
    <MantineProvider>
      <StepTimesTab steps={steps} />
    </MantineProvider>,
  );
}

describe('StepTimesTab', () => {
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

  it('says so when no step is completed yet', () => {
    renderTab([]);
    expect(screen.getByText('Noch keine abgeschlossenen Schritte.')).toBeInTheDocument();
  });

  it('shows the elicitation time per condition and the total', () => {
    renderTab([
      { step: 'WELCOME', completedAt: '2026-11-10T10:00:00Z', durationSeconds: null },
      { step: 'BLOCK_1_ROUTE', completedAt: '2026-11-10T10:05:00Z', durationSeconds: 300 },
      { step: 'BLOCK_2_PERSONALIZATION', completedAt: '2026-11-10T10:07:05Z', durationSeconds: 125 },
    ]);

    expect(screen.getByText('Swipe: 2:05 min')).toBeInTheDocument();
    expect(screen.getByText('Gesamt: 7:05 min')).toBeInTheDocument();
    expect(screen.getByText('Block 2 · Personalisierung')).toBeInTheDocument();
  });
});
