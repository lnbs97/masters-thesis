import { useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { Button, Center, Loader, Stack, Text, Title } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { getSwipeDeck } from '../../api/pois';
import { saveSwipe } from '../../api/profiling';
import { errorMessage, type PoiSummary, type SwipeType } from '../../api/types';
import { DEFAULT_TRIP_CONFIG } from '../../config';
import { loadTripConfig } from '../tripConfig';
import { SwipeDeck } from '../../components/SwipeDeck';
import { ErrorNotice } from '../../components/ErrorNotice';
import type { StepScreenProps } from './types';

export function SwipeScreen({ onCompleted, advancing }: StepScreenProps) {
  const tripConfig = loadTripConfig() ?? DEFAULT_TRIP_CONFIG;
  const start = { latitude: tripConfig.latitude, longitude: tripConfig.longitude };

  const deckQuery = useQuery({
    queryKey: ['swipe-deck', tripConfig.latitude, tripConfig.longitude, tripConfig.radiusMeters],
    queryFn: () =>
      getSwipeDeck(tripConfig.latitude, tripConfig.longitude, tripConfig.radiusMeters),
    staleTime: Infinity,
  });

  const deck = deckQuery.data ?? [];

  const [cursor, setCursor] = useState(0);

  const swipe = useMutation({
    mutationFn: ({ poiId, type }: { poiId: string; type: SwipeType }) => saveSwipe(poiId, type),
    onError: (error) =>
      notifications.show({
        color: 'red',
        message: `Das konnte nicht gespeichert werden — ${errorMessage(error)}`,
      }),
  });

  if (deckQuery.isLoading) {
    return (
      <Center mih={420}>
        <Loader />
      </Center>
    );
  }
  if (deckQuery.isError) {
    return <ErrorNotice error={deckQuery.error} title="Orte konnten nicht geladen werden" />;
  }

  const judged = Math.min(cursor, deck.length);
  const canContinue = judged >= deck.length;

  const handleDecision = (poi: PoiSummary, type: SwipeType) => {
    swipe.mutate({ poiId: poi.id, type });
    setCursor((value) => value + 1);
  };

  return (
    <Stack gap="lg" align="center">
      <Title order={2}>Welche Orte sprechen dich an?</Title>
      <Text c="dimmed">
        Wische die Karte oder nutze die ← / → Pfeiltasten. {judged} von {deck.length}{' '}
        bewertet.
      </Text>
      <SwipeDeck pois={deck} cursor={cursor} start={start} onDecision={handleDecision} />
      {canContinue && (
        <Button size="md" loading={advancing} onClick={() => onCompleted()}>
          Weiter
        </Button>
      )}
    </Stack>
  );
}
