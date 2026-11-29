import { useCallback, useEffect, useState } from 'react';
import { Button, Group, Stack, Text } from '@mantine/core';
import type { PoiSummary, SwipeType } from '../api/types';
import { haversineMeters, type LngLat } from '../study/geometry';
import { SwipeCard } from './SwipeCard';

interface SwipeDeckProps {
  pois: PoiSummary[];
  cursor: number;
  start: { latitude: number; longitude: number };
  onDecision: (poi: PoiSummary, type: SwipeType) => void;
}

function distanceLabel(poi: PoiSummary, start: { latitude: number; longitude: number }): string {
  const a: LngLat = [start.longitude, start.latitude];
  const b: LngLat = [poi.longitude, poi.latitude];
  const meters = haversineMeters(a, b);
  return meters >= 1000 ? `${(meters / 1000).toFixed(1)} km` : `${Math.round(meters)} m`;
}

// Desktop-first: Like / Dislike buttons and the left/right arrow keys are the
// primary controls; pointer-drag on the top card is a bonus.
export function SwipeDeck({ pois, cursor, start, onDecision }: SwipeDeckProps) {
  const current = pois[cursor];
  // Decision from a button / arrow key whose swipe animation is still playing.
  const [pending, setPending] = useState<SwipeType | null>(null);

  // Final step for both paths (drag and button/key): record and reset.
  const commit = useCallback(
    (type: SwipeType) => {
      setPending(null);
      if (current) onDecision(current, type);
    },
    [current, onDecision],
  );

  // Buttons and arrow keys only start the animation; the card commits when
  // it has flown off. Further input is ignored until then (incl. key repeat).
  const decide = useCallback(
    (type: SwipeType) => {
      if (current && !pending) setPending(type);
    },
    [current, pending],
  );

  useEffect(() => {
    function onKey(event: KeyboardEvent) {
      if (event.key === 'ArrowLeft') decide('DISLIKE');
      else if (event.key === 'ArrowRight') decide('LIKE');
    }
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [decide]);

  if (!current) {
    return (
      <Text c="dimmed" ta="center">
        Das waren alle — mach weiter, wenn du bereit bist.
      </Text>
    );
  }

  const upcoming = pois.slice(cursor, cursor + 3);

  return (
    <Stack align="center" gap="lg">
      <div style={{ position: 'relative', width: 'min(400px, 92vw)', aspectRatio: '400 / 620' }}>
        {upcoming
          .map((poi, offset) => (
            <SwipeCard
              key={poi.id}
              poi={poi}
              distanceLabel={distanceLabel(poi, start)}
              interactive={offset === 0}
              offset={offset}
              onSwipe={offset === 0 ? commit : undefined}
              forcedDecision={offset === 0 ? pending : null}
            />
          ))
          .reverse()}
      </div>
      <Group>
        <Button size="md" variant="light" color="red" disabled={!!pending} onClick={() => decide('DISLIKE')}>
          ✕ Nicht für mich (←)
        </Button>
        <Button size="md" variant="light" color="green" disabled={!!pending} onClick={() => decide('LIKE')}>
          ♥ Interessant (→)
        </Button>
      </Group>
    </Stack>
  );
}
