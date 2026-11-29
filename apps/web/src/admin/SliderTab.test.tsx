import { beforeEach, describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MantineProvider } from '@mantine/core';
import { SliderTab } from './SliderTab';

function renderTab(values: Parameters<typeof SliderTab>[0]['values']) {
  return render(
    <MantineProvider>
      <SliderTab values={values} />
    </MantineProvider>,
  );
}

describe('SliderTab', () => {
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

  it('says so when the sliders are not saved yet', () => {
    renderTab([]);
    expect(screen.getByText('Noch keine Slider-Werte.')).toBeInTheDocument();
  });

  it('shows the stored values on the scale of the interface', () => {
    // 0.35 as a float comes back as 0.3499999940395355.
    renderTab([
      { category: 'NATURE', value: 0.3499999940395355 },
      { category: 'ART', value: 0 },
    ]);

    expect(screen.getByText('Natur')).toBeInTheDocument();
    expect(screen.getByText('35')).toBeInTheDocument();
    expect(screen.getByText('0')).toBeInTheDocument();
  });
});
