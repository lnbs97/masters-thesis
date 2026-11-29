import { Button, Card, Grid, Group, ScrollArea, Stack, Text, Title } from '@mantine/core';
import { loadAllCachedRoutes, loadTripConfig } from '../tripConfig';
import { DEFAULT_TRIP_CONFIG } from '../../config';
import { BLOCK_ORDER } from '../steps';
import { TRAVEL_VERB } from '../useBlockRoute';
import { RouteMap } from '../../components/RouteMap';
import { WaypointList } from '../../components/WaypointList';
import type { StepScreenProps } from './types';

const MAP_HEIGHT = 440;

export function ComparisonScreen({ onCompleted, advancing }: StepScreenProps) {
  const routes = loadAllCachedRoutes();
  const travelVerb = TRAVEL_VERB[(loadTripConfig() ?? DEFAULT_TRIP_CONFIG).transportMode];

  return (
    <Stack gap="lg">
      <Title order={2}>Die drei Routen im Vergleich</Title>
      <Text c="dimmed">
        Betrachte alle drei Routen zusammen. Die interviewende Person wird dich bitten, sie zu
        vergleichen.
      </Text>

      <Stack gap="lg">
        {BLOCK_ORDER.map((block, index) => {
          const route = routes[index];
          return (
            <Card withBorder padding="md" radius="md" key={index}>
              <Text fw={600} mb="xs">
                Route {index + 1} · {block}
              </Text>
              {route ? (
                <>
                  <Text size="sm" c="dimmed" mb="sm">
                    {route.waypoints.length} Stopps · {route.actualTripDurationMinutes} Min
                  </Text>
                  <Grid gutter="md">
                    <Grid.Col span={7}>
                      <RouteMap
                        height={MAP_HEIGHT}
                        legs={route.legs}
                        waypoints={route.waypoints}
                        start={route.startLocation}
                      />
                    </Grid.Col>
                    <Grid.Col span={5}>
                      <ScrollArea h={MAP_HEIGHT} offsetScrollbars>
                        <WaypointList
                          waypoints={route.waypoints}
                          legs={route.legs}
                          travelVerb={travelVerb}
                        />
                      </ScrollArea>
                    </Grid.Col>
                  </Grid>
                </>
              ) : (
                <Text size="sm" c="dimmed">
                  Route nicht verfügbar.
                </Text>
              )}
            </Card>
          );
        })}
      </Stack>

      <Group justify="flex-end">
        <Button size="md" loading={advancing} onClick={() => onCompleted()}>
          Weiter
        </Button>
      </Group>
    </Stack>
  );
}
