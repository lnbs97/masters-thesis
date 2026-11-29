import 'maplibre-gl/dist/maplibre-gl.css';
import { useMemo, useState } from 'react';
import Map, {
  Layer,
  Marker,
  Popup,
  Source,
  type MapLayerMouseEvent,
} from 'react-map-gl/maplibre';
import { Stack, Text } from '@mantine/core';
import type { RouteTrace, TraceCandidate } from '../api/adminTypes';
import { MAP_STYLE_URL } from '../config';
import { boundsOf, decodeLegs, type LngLat } from '../study/geometry';
import { CATEGORY_LABELS } from './labels';
import {
  candidatesFeatureCollection,
  focusFeatures,
  type TraceStage,
} from './traceStages';

interface TraceMapProps {
  trace: RouteTrace;
  stage: TraceStage;
  // Stage 3: the discarded candidate whose nearest selected POI is shown.
  focus: TraceCandidate | null;
  height: number;
}

export function TraceMap({ trace, stage, focus, height }: TraceMapProps) {
  const [popupId, setPopupId] = useState<string | null>(null);
  const { candidates, route } = trace;

  const initialViewState = useMemo(() => {
    const points: LngLat[] = [
      ...candidates.map((c) => [c.longitude, c.latitude] as LngLat),
      [route.startLocation.longitude, route.startLocation.latitude],
    ];
    const bounds = boundsOf(points);
    return bounds
      ? { bounds: [bounds.min, bounds.max] as [LngLat, LngLat], fitBoundsOptions: { padding: 48 } }
      : { longitude: route.startLocation.longitude, latitude: route.startLocation.latitude, zoom: 12 };
    // Fit once; switching stages must not move the camera.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const data = useMemo(() => candidatesFeatureCollection(stage, candidates), [stage, candidates]);
  const focusData = useMemo(
    () => (stage === 'MMR' && focus ? focusFeatures(focus, candidates) : null),
    [stage, focus, candidates],
  );
  const routeLines = useMemo(
    () => ({
      type: 'FeatureCollection' as const,
      features: decodeLegs(route.legs).map((coordinates) => ({
        type: 'Feature' as const,
        properties: {},
        geometry: { type: 'LineString' as const, coordinates },
      })),
    }),
    [route.legs],
  );

  const popupCandidate = candidates.find((c) => c.poiId === popupId) ?? null;
  const visited = candidates.filter((c) => c.visitOrder !== null);

  const onClick = (event: MapLayerMouseEvent) => {
    const feature = event.features?.[0];
    setPopupId(feature ? String(feature.properties?.id) : null);
  };

  return (
    <div style={{ height, borderRadius: 8, overflow: 'hidden' }}>
      <Map
        initialViewState={initialViewState}
        mapStyle={MAP_STYLE_URL}
        interactiveLayerIds={['candidates']}
        onClick={onClick}
        cursor="pointer"
      >
        {stage === 'ROUTE' && (
          <Source id="route" type="geojson" data={routeLines}>
            <Layer
              id="route-line"
              type="line"
              layout={{ 'line-cap': 'round', 'line-join': 'round' }}
              paint={{ 'line-color': '#1c7ed6', 'line-width': 4, 'line-opacity': 0.8 }}
            />
          </Source>
        )}

        <Source id="candidates" type="geojson" data={data}>
          <Layer
            id="candidates"
            type="circle"
            paint={{
              'circle-color': ['get', 'color'],
              'circle-radius': ['get', 'radius'],
              'circle-opacity': ['get', 'opacity'],
              'circle-stroke-width': 1,
              'circle-stroke-color': '#212529',
              'circle-stroke-opacity': ['get', 'opacity'],
            }}
          />
        </Source>

        {focusData && (
          <>
            <Source id="focus-line" type="geojson" data={focusData.line}>
              <Layer
                id="focus-line"
                type="line"
                paint={{ 'line-color': '#e8590c', 'line-width': 2.5, 'line-dasharray': [2, 1.5] }}
              />
            </Source>
            <Source id="focus-points" type="geojson" data={focusData.points}>
              <Layer
                id="focus-points"
                type="circle"
                paint={{
                  'circle-radius': 11,
                  'circle-color': 'rgba(0,0,0,0)',
                  'circle-stroke-width': 3,
                  'circle-stroke-color': '#e8590c',
                }}
              />
            </Source>
          </>
        )}

        <Marker
          longitude={route.startLocation.longitude}
          latitude={route.startLocation.latitude}
          color="#e8590c"
        />

        {stage === 'ROUTE' &&
          visited.map((candidate) => (
            <Marker
              key={candidate.poiId}
              longitude={candidate.longitude}
              latitude={candidate.latitude}
              style={{ pointerEvents: 'none' }}
            >
              <div
                style={{
                  background: '#1c7ed6',
                  color: '#fff',
                  borderRadius: '50%',
                  width: 24,
                  height: 24,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  fontSize: 12,
                  fontWeight: 700,
                  border: '2px solid #fff',
                }}
              >
                {candidate.visitOrder}
              </div>
            </Marker>
          ))}

        {popupCandidate && (
          <Popup
            longitude={popupCandidate.longitude}
            latitude={popupCandidate.latitude}
            anchor="bottom"
            offset={12}
            maxWidth="260px"
            // Clicking another POI must switch the popup with one click (see PoiMapPage).
            closeOnClick={false}
            onClose={() => setPopupId(null)}
          >
            <CandidatePopup candidate={popupCandidate} />
          </Popup>
        )}
      </Map>
    </div>
  );
}

function CandidatePopup({ candidate }: { candidate: TraceCandidate }) {
  return (
    <Stack gap={2} style={{ color: '#212529' }}>
      <Text fw={700}>{candidate.name ?? candidate.poiId}</Text>
      <Text size="xs">{CATEGORY_LABELS[candidate.category]}</Text>
      <Text size="xs">
        Rang {candidate.rank} · Score {candidate.score.toFixed(3)}
      </Text>
      <Text size="xs">
        {candidate.mmrOrder !== null
          ? `MMR: Platz ${candidate.mmrOrder}`
          : candidate.nearestSelectedName
            ? `MMR: verworfen (ähnlich zu ${candidate.nearestSelectedName}, ${candidate.nearestSelectedSimilarity?.toFixed(2)})`
            : 'MMR: verworfen'}
      </Text>
      <Text size="xs">
        {candidate.visitOrder !== null ? `Route: Stopp ${candidate.visitOrder}` : 'Route: nicht besucht'}
      </Text>
    </Stack>
  );
}
