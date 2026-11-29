import { Fragment, useState } from 'react';
import {
  Badge,
  Card,
  CloseButton,
  Group,
  Image,
  Modal,
  Spoiler,
  Stack,
  Text,
  UnstyledButton,
} from '@mantine/core';
import type { LegResponse, WaypointResponse } from '../api/types';

function formatTime(iso: string): string {
  const date = new Date(iso);
  return Number.isNaN(date.getTime())
    ? ''
    : date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

function formatDistance(meters: number): string {
  return meters < 1000 ? `${Math.round(meters)} m` : `${(meters / 1000).toFixed(1)} km`;
}

function TravelStep({
  leg,
  verb,
  suffix,
}: {
  leg: LegResponse | undefined;
  verb: string;
  suffix?: string;
}) {
  if (!leg) return null;
  const minutes = leg.travelDurationMinutes < 1 ? '<1' : leg.travelDurationMinutes;
  return (
    <Group gap={6} pl="md" py={2} c="dimmed" wrap="nowrap">
      <Text size="xs">↓</Text>
      <Text size="xs">
        {minutes} Min {verb}
        {suffix ? ` ${suffix}` : ''} · {formatDistance(leg.distanceMeters)}
      </Text>
    </Group>
  );
}

interface EnlargedPhoto {
  src: string;
  name: string;
}

// Full-size photo on a dark backdrop. Closes via the X, Escape, or a click
// outside the image (Mantine's overlay click).
function PhotoLightbox({ photo, onClose }: { photo: EnlargedPhoto | null; onClose: () => void }) {
  return (
    <Modal
      opened={photo !== null}
      onClose={onClose}
      centered
      size="auto"
      padding={0}
      withCloseButton={false}
      overlayProps={{ backgroundOpacity: 0.85 }}
      styles={{ content: { background: 'transparent', boxShadow: 'none' } }}
    >
      <CloseButton
        aria-label="Bild schließen"
        onClick={onClose}
        size="xl"
        variant="transparent"
        c="white"
        pos="fixed"
        top={16}
        right={16}
        style={{ zIndex: 1 }}
      />
      {photo && (
        <Image
          src={photo.src}
          alt={photo.name}
          fit="contain"
          radius="sm"
          maw="90vw"
          mah="85vh"
          w="auto"
          h="auto"
        />
      )}
    </Modal>
  );
}

interface WaypointListProps {
  waypoints: WaypointResponse[];
  legs?: LegResponse[];
  // "gehen" / "Rad fahren" / "fahren", from the trip's transport mode.
  travelVerb?: string;
}

export function WaypointList({
  waypoints,
  legs = [],
  travelVerb = 'unterwegs',
}: WaypointListProps) {
  const [enlarged, setEnlarged] = useState<EnlargedPhoto | null>(null);

  if (waypoints.length === 0) {
    return <Text c="dimmed">Keine Stopps auf dieser Route.</Text>;
  }

  const inboundLeg = (toIndex: number) => legs.find((leg) => leg.toWaypointIndex === toIndex);
  const returnLeg = legs.find((leg) => leg.toWaypointIndex === null);

  return (
    <Stack gap={4}>
      {waypoints.map((waypoint, index) => (
        <Fragment key={index}>
          <TravelStep leg={inboundLeg(index)} verb={travelVerb} />
          <Card withBorder padding="sm" radius="md">
            <Group wrap="nowrap" align="flex-start">
              <Badge circle size="lg" variant="filled" color="blue" style={{ flexShrink: 0 }}>
                {index + 1}
              </Badge>
              {waypoint.photo && (
                <UnstyledButton
                  aria-label={`Bild von ${waypoint.name} vergrößern`}
                  onClick={() => setEnlarged({ src: waypoint.photo!, name: waypoint.name })}
                  style={{ flexShrink: 0, cursor: 'zoom-in' }}
                >
                  <Image
                    src={waypoint.photo}
                    w={72}
                    h={72}
                    radius="sm"
                    alt=""
                    style={{ objectFit: 'cover' }}
                  />
                </UnstyledButton>
              )}
              <Stack gap={2}>
                <Text fw={600}>{waypoint.name}</Text>
                <Text size="sm" c="dimmed">
                  Ankunft {formatTime(waypoint.estimatedArrival)} ·{' '}
                  {waypoint.visitDurationMinutes} Min Aufenthalt
                </Text>
                {waypoint.description && (
                  <Stack gap={2}>
                    <Spoiler
                      maxHeight={60}
                      showLabel="Mehr anzeigen"
                      hideLabel="Weniger anzeigen"
                      fz="sm"
                    >
                      <Text size="sm">{waypoint.description}</Text>
                    </Spoiler>
                    <Text size="xs" c="dimmed">
                      Quelle: Wikipedia (CC BY-SA)
                    </Text>
                  </Stack>
                )}
              </Stack>
            </Group>
          </Card>
        </Fragment>
      ))}
      <TravelStep leg={returnLeg} verb={travelVerb} suffix="zurück zum Start" />
      <PhotoLightbox photo={enlarged} onClose={() => setEnlarged(null)} />
    </Stack>
  );
}
