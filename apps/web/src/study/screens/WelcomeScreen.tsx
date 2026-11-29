import { useState } from 'react';
import {
  Button,
  Grid,
  Group,
  NumberInput,
  SegmentedControl,
  Stack,
  Text,
  Title,
} from '@mantine/core';
import { DEFAULT_TRIP_CONFIG } from '../../config';
import type { TransportMode, TripConfiguration } from '../../api/types';
import { loadTripConfig, saveTripConfig } from '../tripConfig';
import { RouteMap } from '../../components/RouteMap';
import type { StepScreenProps } from './types';

export function WelcomeScreen({ onCompleted, advancing }: StepScreenProps) {
  const [config, setConfig] = useState<TripConfiguration>(
    () => loadTripConfig() ?? DEFAULT_TRIP_CONFIG,
  );

  const patch = (partial: Partial<TripConfiguration>) =>
    setConfig((current) => ({ ...current, ...partial }));

  const start = () => {
    saveTripConfig(config);
    onCompleted();
  };

  return (
    <Stack gap="lg">
      <Title order={2}>Willkommen</Title>
      <Text c="dimmed" maw={720}>
        Du wirst drei Sightseeing-Routen erstellen und bewerten. Wähle zunächst, wo die
        Routen starten sollen und wie lange du unterwegs sein möchtest. Klicke auf die Karte,
        um den Startpunkt zu verschieben.
      </Text>

      <Grid gutter="xl">
        <Grid.Col span={7}>
          <RouteMap
            height={480}
            pickable
            start={{ latitude: config.latitude, longitude: config.longitude }}
            onPick={(point) => patch(point)}
          />
        </Grid.Col>
        <Grid.Col span={5}>
          <Stack>
            <div>
              <Text size="sm" fw={600}>
                Startpunkt
              </Text>
              <Text size="sm" c="dimmed">
                {config.latitude.toFixed(4)}, {config.longitude.toFixed(4)}
              </Text>
            </div>

            <SegmentedControl
              value={config.transportMode}
              onChange={(value) => patch({ transportMode: value as TransportMode })}
              data={[
                { label: 'Zu Fuß', value: 'FOOT' },
                { label: 'Rad', value: 'BICYCLE' },
                { label: 'Auto', value: 'CAR' },
              ]}
            />

            <NumberInput
              label="Suchradius (km)"
              value={config.radiusMeters / 1000}
              onChange={(value) => patch({ radiusMeters: (Number(value) || 0) * 1000 })}
              min={0.5}
              max={20}
              step={0.5}
              decimalScale={1}
            />

            <NumberInput
              label="Reisedauer (Minuten)"
              value={config.durationMinutes}
              onChange={(value) => patch({ durationMinutes: Number(value) || 0 })}
              min={30}
              max={480}
              step={15}
            />

            <Group justify="flex-end" mt="md">
              <Button size="md" onClick={start} loading={advancing}>
                Studie starten
              </Button>
            </Group>
          </Stack>
        </Grid.Col>
      </Grid>
    </Stack>
  );
}
