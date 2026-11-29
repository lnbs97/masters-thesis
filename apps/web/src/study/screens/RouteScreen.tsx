import { Button, Center, Grid, Group, Loader, ScrollArea, Stack, Text, Title } from '@mantine/core';
import { RouteMap } from '../../components/RouteMap';
import { WaypointList } from '../../components/WaypointList';
import { ErrorNotice } from '../../components/ErrorNotice';
import { useBlockRoute } from '../useBlockRoute';
import type { StepScreenProps } from './types';

export function RouteScreen({ progress, onCompleted, advancing }: StepScreenProps) {
  const { travelVerb, routeQuery } = useBlockRoute(progress);

  if (routeQuery.isLoading) {
    return (
      <Center mih={420}>
        <Stack align="center" gap="xs">
          <Loader />
          <Text c="dimmed">Deine Route wird geplant…</Text>
        </Stack>
      </Center>
    );
  }
  if (routeQuery.isError || !routeQuery.data) {
    return <ErrorNotice error={routeQuery.error} title="Route konnte nicht geplant werden" />;
  }

  const route = routeQuery.data;
  const km = Math.round(route.totalTripDistanceMeters / 100) / 10;

  return (
    <Stack gap="lg">
      <Title order={2}>Deine Route</Title>
      <Grid gutter="xl">
        <Grid.Col span={7}>
          <RouteMap
            height={560}
            legs={route.legs}
            waypoints={route.waypoints}
            start={route.startLocation}
          />
        </Grid.Col>
        <Grid.Col span={5}>
          <ScrollArea.Autosize mah={560}>
            {route.waypoints.length === 0 ? (
              <Text c="dimmed">
                Für diese Einstellungen konnte keine Route erstellt werden. Du kannst trotzdem
                fortfahren.
              </Text>
            ) : (
              <>
                <Text size="sm" c="dimmed" mb="sm">
                  {route.waypoints.length} Stopps · {km} km · {route.actualTripDurationMinutes} Min
                  gesamt
                </Text>
                <WaypointList waypoints={route.waypoints} legs={route.legs} travelVerb={travelVerb} />
              </>
            )}
          </ScrollArea.Autosize>
        </Grid.Col>
      </Grid>
      <Group justify="flex-end">
        <Button size="md" loading={advancing} onClick={() => onCompleted(route.routeId)}>
          Weiter
        </Button>
      </Group>
    </Stack>
  );
}
