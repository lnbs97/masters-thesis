import 'maplibre-gl/dist/maplibre-gl.css';
import { useMemo } from 'react';
import Map, { Layer, Marker, Source, type MapLayerMouseEvent } from 'react-map-gl/maplibre';
import { MAP_STYLE_URL } from '../config';
import type { LegResponse, WaypointResponse } from '../api/types';
import { decodeLegs, routeBounds, type LngLat } from '../study/geometry';

interface LatLng {
  latitude: number;
  longitude: number;
}

interface RouteMapProps {
  legs?: LegResponse[];
  waypoints?: WaypointResponse[];
  start?: LatLng | null;
  height: number;
  pickable?: boolean;
  onPick?: (point: LatLng) => void;
}

function lineFeatureCollection(legs: LegResponse[]) {
  return {
    type: 'FeatureCollection' as const,
    features: decodeLegs(legs).map((coordinates) => ({
      type: 'Feature' as const,
      properties: {},
      geometry: { type: 'LineString' as const, coordinates },
    })),
  };
}

export function RouteMap({
  legs = [],
  waypoints = [],
  start,
  height,
  pickable = false,
  onPick,
}: RouteMapProps) {
  const initialViewState = useMemo(() => {
    const hasRoute = legs.length > 0 || waypoints.length > 0;
    const extra: LngLat[] = hasRoute && start ? [[start.longitude, start.latitude]] : [];
    const bounds = hasRoute ? routeBounds(legs, waypoints, extra) : null;
    if (bounds) {
      return {
        bounds: [bounds.min, bounds.max] as [LngLat, LngLat],
        fitBoundsOptions: { padding: 96 },
      };
    }
    return {
      longitude: start?.longitude ?? 6.7943,
      latitude: start?.latitude ?? 51.22,
      zoom: 13,
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  return (
    <div style={{ height, borderRadius: 8, overflow: 'hidden' }}>
      <Map
        initialViewState={initialViewState}
        mapStyle={MAP_STYLE_URL}
        cursor={pickable ? 'crosshair' : undefined}
        onClick={
          pickable && onPick
            ? (event: MapLayerMouseEvent) =>
                onPick({ latitude: event.lngLat.lat, longitude: event.lngLat.lng })
            : undefined
        }
      >
        {legs.length > 0 && (
          <Source id="route" type="geojson" data={lineFeatureCollection(legs)}>
            <Layer
              id="route-line"
              type="line"
              layout={{ 'line-cap': 'round', 'line-join': 'round' }}
              paint={{ 'line-color': '#1c7ed6', 'line-width': 4 }}
            />
          </Source>
        )}

        {start && <Marker longitude={start.longitude} latitude={start.latitude} color="#e8590c" />}

        {waypoints.map((waypoint, index) => (
          <Marker key={index} longitude={waypoint.longitude} latitude={waypoint.latitude}>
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
              {index + 1}
            </div>
          </Marker>
        ))}
      </Map>
    </div>
  );
}
