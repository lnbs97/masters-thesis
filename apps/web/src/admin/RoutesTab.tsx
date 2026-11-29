import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Badge, Button, Grid, Group, SegmentedControl, Stack, Text } from '@mantine/core';
import type { BlockRoute } from '../api/adminTypes';
import { RouteMap } from '../components/RouteMap';
import { WaypointList } from '../components/WaypointList';
import { BLOCK_LABELS, formatGenerationTime, TRANSPORT_LABELS, TRAVEL_VERBS } from './labels';

function formatDistance(meters: number): string {
  return meters < 1000 ? `${Math.round(meters)} m` : `${(meters / 1000).toFixed(1)} km`;
}

export function RoutesTab({ routes }: { routes: BlockRoute[] }) {
  const [position, setPosition] = useState<number | null>(null);
  if (routes.length === 0) return <Text c="dimmed">Noch keine Routen angezeigt.</Text>;

  const selected = routes.find((r) => r.blockPosition === position) ?? routes[0];
  const { route } = selected;

  return (
    <Stack>
      <Group justify="space-between">
        <SegmentedControl
          value={String(selected.blockPosition)}
          onChange={(value) => setPosition(Number(value))}
          data={routes.map((r) => ({
            value: String(r.blockPosition),
            label: `Block ${r.blockPosition} · ${BLOCK_LABELS[r.blockType]}`,
          }))}
        />
        <Button
          component={Link}
          to={`/admin/routes/${route.routeId}/trace`}
          variant="light"
          size="compact-md"
        >
          Entscheidungsweg ansehen
        </Button>
      </Group>
      <Group gap="xs">
        <Badge variant="light">{route.waypoints.length} Stopps</Badge>
        <Badge variant="light">{formatDistance(route.totalTripDistanceMeters)}</Badge>
        <Badge variant="light">
          {route.actualTripDurationMinutes} von {selected.durationMinutes} Min
        </Badge>
        <Badge variant="light">{TRANSPORT_LABELS[selected.transportMode]}</Badge>
        <Badge variant="light">Radius {formatDistance(selected.radiusMeters)}</Badge>
        {selected.generationMillis !== null && (
          <Badge variant="light">Generierung {formatGenerationTime(selected.generationMillis)}</Badge>
        )}
      </Group>
      <Grid>
        <Grid.Col span={{ base: 12, md: 7 }}>
          {/* Keyed so the map re-fits to the selected route's bounds. */}
          <RouteMap
            key={route.routeId}
            legs={route.legs}
            waypoints={route.waypoints}
            start={route.startLocation}
            height={560}
          />
        </Grid.Col>
        <Grid.Col span={{ base: 12, md: 5 }}>
          <WaypointList
            waypoints={route.waypoints}
            legs={route.legs}
            travelVerb={TRAVEL_VERBS[selected.transportMode]}
          />
        </Grid.Col>
      </Grid>
    </Stack>
  );
}
