import 'maplibre-gl/dist/maplibre-gl.css';
import { useMemo, useRef, useState } from 'react';
import Map, {
  Layer,
  Popup,
  Source,
  type MapLayerMouseEvent,
  type MapRef,
} from 'react-map-gl/maplibre';
import type { GeoJSONSource } from 'maplibre-gl';
import {
  Badge,
  Checkbox,
  Grid,
  Group,
  Image,
  Loader,
  Paper,
  Stack,
  Text,
  Title,
} from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { getPoi, getPois } from '../api/admin';
import type { PoiDetail, PoiMarker } from '../api/adminTypes';
import { POI_CATEGORIES, type PoiCategory } from '../api/types';
import { ErrorNotice } from '../components/ErrorNotice';
import { MAP_STYLE_URL } from '../config';
import { boundsOf, type LngLat } from '../study/geometry';
import { useAdminSecret } from './adminSession';
import { CATEGORY_COLORS, CATEGORY_LABELS } from './labels';
import { CATEGORY_COLOR_EXPRESSION, toFeatureCollection } from './poiGeo';

const SOURCE_ID = 'pois';

export function PoiMapPage() {
  const secret = useAdminSecret();
  const query = useQuery({
    queryKey: ['admin', 'pois'],
    queryFn: () => getPois(secret ?? ''),
    enabled: secret !== null,
    staleTime: 5 * 60_000,
  });

  if (query.isPending) return <Loader />;
  if (query.isError) return <ErrorNotice error={query.error} />;
  return <PoiMap pois={query.data} />;
}

function PoiMap({ pois }: { pois: PoiMarker[] }) {
  const mapRef = useRef<MapRef>(null);
  const secret = useAdminSecret();
  const [hidden, setHidden] = useState<ReadonlySet<PoiCategory>>(new Set());
  const [selected, setSelected] = useState<{ id: string; lng: number; lat: number } | null>(null);

  const counts = useMemo(() => {
    const result = {} as Record<PoiCategory, number>;
    POI_CATEGORIES.forEach((category) => (result[category] = 0));
    pois.forEach((poi) => (result[poi.category] += 1));
    return result;
  }, [pois]);

  const visible = useMemo(() => pois.filter((poi) => !hidden.has(poi.category)), [pois, hidden]);
  const data = useMemo(() => toFeatureCollection(visible), [visible]);

  const initialViewState = useMemo(() => {
    const bounds = boundsOf(pois.map((poi) => [poi.longitude, poi.latitude] as LngLat));
    return bounds
      ? { bounds: [bounds.min, bounds.max] as [LngLat, LngLat], fitBoundsOptions: { padding: 48 } }
      : { longitude: 6.7943, latitude: 51.22, zoom: 11 };
    // Fit once, when the catalog first arrives; filters must not move the camera.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const toggle = (category: PoiCategory) =>
    setHidden((current) => {
      const next = new Set(current);
      if (next.has(category)) next.delete(category);
      else next.add(category);
      return next;
    });

  const onClick = async (event: MapLayerMouseEvent) => {
    const feature = event.features?.[0];
    if (!feature || feature.geometry.type !== 'Point') {
      setSelected(null);
      return;
    }
    const [lng, lat] = feature.geometry.coordinates;
    if (feature.layer.id === 'clusters') {
      const map = mapRef.current?.getMap();
      const source = map?.getSource(SOURCE_ID) as GeoJSONSource | undefined;
      const zoom = await source?.getClusterExpansionZoom(Number(feature.properties?.cluster_id));
      if (zoom !== undefined) map?.easeTo({ center: [lng, lat], zoom });
      return;
    }
    setSelected({ id: String(feature.properties?.id), lng, lat });
  };

  const detail = useQuery({
    queryKey: ['admin', 'poi', selected?.id],
    queryFn: () => getPoi(secret ?? '', selected?.id ?? ''),
    enabled: secret !== null && selected !== null,
  });

  return (
    <Stack>
      <Group justify="space-between" align="baseline">
        <Title order={2}>POI-Katalog</Title>
        <Text c="dimmed">
          {visible.length} von {pois.length} POIs sichtbar
        </Text>
      </Group>
      <Grid>
        <Grid.Col span={{ base: 12, md: 3 }}>
          <Paper withBorder p="md">
            <Stack gap="xs">
              <Text fw={600}>Kategorien</Text>
              {POI_CATEGORIES.map((category) => (
                <Checkbox
                  key={category}
                  checked={!hidden.has(category)}
                  onChange={() => toggle(category)}
                  color={CATEGORY_COLORS[category]}
                  label={
                    <Group gap={6}>
                      <span
                        aria-hidden
                        style={{
                          width: 10,
                          height: 10,
                          borderRadius: '50%',
                          background: CATEGORY_COLORS[category],
                          border: '1px solid rgba(0,0,0,0.35)',
                        }}
                      />
                      {CATEGORY_LABELS[category]}
                      <Text span c="dimmed" size="sm">
                        {counts[category]}
                      </Text>
                    </Group>
                  }
                />
              ))}
            </Stack>
          </Paper>
        </Grid.Col>
        <Grid.Col span={{ base: 12, md: 9 }}>
          <div style={{ height: 640, borderRadius: 8, overflow: 'hidden' }}>
            <Map
              ref={mapRef}
              initialViewState={initialViewState}
              mapStyle={MAP_STYLE_URL}
              interactiveLayerIds={['clusters', 'points']}
              onClick={onClick}
              cursor="pointer"
            >
              <Source id={SOURCE_ID} type="geojson" data={data} cluster clusterMaxZoom={14} clusterRadius={45}>
                <Layer
                  id="clusters"
                  type="circle"
                  filter={['has', 'point_count']}
                  paint={{
                    'circle-color': '#343a40',
                    'circle-opacity': 0.85,
                    'circle-radius': ['step', ['get', 'point_count'], 14, 25, 18, 100, 24],
                  }}
                />
                <Layer
                  id="cluster-count"
                  type="symbol"
                  filter={['has', 'point_count']}
                  layout={{
                    'text-field': ['get', 'point_count_abbreviated'],
                    'text-font': ['Noto Sans Regular'],
                    'text-size': 12,
                  }}
                  paint={{ 'text-color': '#ffffff' }}
                />
                <Layer
                  id="points"
                  type="circle"
                  filter={['!', ['has', 'point_count']]}
                  paint={{
                    'circle-color': CATEGORY_COLOR_EXPRESSION,
                    'circle-radius': 7,
                    'circle-stroke-width': 1.5,
                    'circle-stroke-color': '#212529',
                  }}
                />
              </Source>

              {selected && (
                <Popup
                  longitude={selected.lng}
                  latitude={selected.lat}
                  anchor="bottom"
                  offset={12}
                  maxWidth="280px"
                  // The popup's own close-on-click would fire onClose after our map
                  // onClick selected the next POI and clear it again. Clicking the map
                  // already closes the popup via onClick.
                  closeOnClick={false}
                  onClose={() => setSelected(null)}
                >
                  {detail.isPending && <Loader size="sm" />}
                  {detail.isError && <Text size="sm">Details nicht verfügbar.</Text>}
                  {detail.data && <PoiPopupContent detail={detail.data} />}
                </Popup>
              )}
            </Map>
          </div>
        </Grid.Col>
      </Grid>
    </Stack>
  );
}

function PoiPopupContent({ detail }: { detail: PoiDetail }) {
  const { marker } = detail;
  return (
    <Stack gap={6} style={{ color: '#212529' }}>
      {detail.photoUrl && <Image src={detail.photoUrl} h={120} radius="sm" alt="" />}
      <Text fw={700}>{marker.displayName ?? marker.id}</Text>
      <Group gap={6}>
        <Badge color={CATEGORY_COLORS[marker.category]} variant="light" c="dark">
          {CATEGORY_LABELS[marker.category]}
        </Badge>
        {marker.visitDurationMinutes !== null && (
          <Text size="xs">{marker.visitDurationMinutes} Min</Text>
        )}
      </Group>
      <Text size="xs">Popularität {marker.popularityScore.toFixed(2)}</Text>
      {detail.description && (
        <Text size="xs" lineClamp={4}>
          {detail.description}
        </Text>
      )}
    </Stack>
  );
}
