import { useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  Alert,
  Anchor,
  Badge,
  Grid,
  Group,
  Loader,
  Paper,
  SegmentedControl,
  Stack,
  Table,
  Text,
  Title,
  UnstyledButton,
} from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { getRouteTrace } from '../api/admin';
import type { RouteTrace, TraceCandidate } from '../api/adminTypes';
import { ApiError } from '../api/types';
import { ErrorNotice } from '../components/ErrorNotice';
import { useAdminSecret } from './adminSession';
import { BLOCK_COLORS, BLOCK_LABELS, CATEGORY_LABELS, formatGenerationTime, shortId } from './labels';
import { TraceMap } from './TraceMap';
import {
  selectedCount,
  TRACE_STAGES,
  topDiscarded,
  visitedInOrder,
  type TraceStage,
} from './traceStages';

const MAP_HEIGHT = 600;

function formatKm(meters: number): string {
  return `${(meters / 1000).toFixed(meters < 10_000 ? 1 : 0)} km`;
}

export function RouteTracePage() {
  const { routeId = '' } = useParams();
  const secret = useAdminSecret();
  const query = useQuery({
    queryKey: ['admin', 'trace', routeId],
    queryFn: () => getRouteTrace(secret ?? '', routeId),
    enabled: secret !== null,
  });

  if (query.isPending) return <Loader />;
  if (query.isError) {
    if (query.error instanceof ApiError && query.error.code === 'NO_TRACE') {
      return (
        <Alert color="yellow" title="Kein Trace gespeichert">
          Diese Route wurde erzeugt, bevor der Entscheidungsweg mitgespeichert wurde.
        </Alert>
      );
    }
    return <ErrorNotice error={query.error} />;
  }
  return <TraceView trace={query.data} />;
}

function TraceView({ trace }: { trace: RouteTrace }) {
  const [stage, setStage] = useState<TraceStage>('CANDIDATES');
  const [focusId, setFocusId] = useState<string | null>(null);

  const focus = useMemo(
    () => trace.candidates.find((c) => c.poiId === focusId) ?? null,
    [trace.candidates, focusId],
  );

  const back = trace.participantId
    ? { to: `/admin/participants/${trace.participantId}`, label: `← Teilnehmer ${shortId(trace.participantId)}` }
    : { to: '/admin/participants', label: '← Alle Teilnehmer' };

  return (
    <Stack>
      <Anchor component={Link} to={back.to} size="sm">
        {back.label}
      </Anchor>
      <Group justify="space-between" align="baseline">
        <Title order={2}>Entscheidungsweg der Route</Title>
        <Group gap="xs">
          {trace.blockType && (
            <Badge color={BLOCK_COLORS[trace.blockType]} variant="light">
              Block {trace.blockPosition} · {BLOCK_LABELS[trace.blockType]}
            </Badge>
          )}
          <Badge variant="outline" color="gray">
            {trace.rankingMethod === 'COSINE_SIMILARITY' ? 'Ranking: Cosine Similarity' : 'Ranking: Popularität'}
          </Badge>
          {trace.generationMillis !== null && (
            <Badge variant="outline" color="gray">
              Generierung: {formatGenerationTime(trace.generationMillis)}
            </Badge>
          )}
        </Group>
      </Group>

      <SegmentedControl
        fullWidth
        value={stage}
        onChange={(value) => setStage(value as TraceStage)}
        data={TRACE_STAGES}
      />

      <Grid>
        <Grid.Col span={{ base: 12, md: 8 }}>
          <TraceMap trace={trace} stage={stage} focus={focus} height={MAP_HEIGHT} />
        </Grid.Col>
        <Grid.Col span={{ base: 12, md: 4 }}>
          <Paper withBorder p="md" mih={MAP_HEIGHT}>
            {stage === 'CANDIDATES' && <CandidatesPanel trace={trace} />}
            {stage === 'RANKING' && <RankingPanel trace={trace} />}
            {stage === 'MMR' && <MmrPanel trace={trace} focusId={focusId} onFocus={setFocusId} />}
            {stage === 'ROUTE' && <RoutePanel trace={trace} />}
          </Paper>
        </Grid.Col>
      </Grid>
    </Stack>
  );
}

function Legend({ items }: { items: { color: string; label: string }[] }) {
  return (
    <Group gap="md">
      {items.map((item) => (
        <Group key={item.label} gap={6}>
          <span
            aria-hidden
            style={{
              width: 12,
              height: 12,
              borderRadius: '50%',
              background: item.color,
              border: '1px solid #212529',
            }}
          />
          <Text size="xs">{item.label}</Text>
        </Group>
      ))}
    </Group>
  );
}

function CandidatesPanel({ trace }: { trace: RouteTrace }) {
  return (
    <Stack gap="sm">
      <Title order={4}>1 · Kandidaten</Title>
      <Text>
        <b>{trace.candidates.length}</b> POIs liegen im Radius von {formatKm(trace.radiusMeters)} um den
        Startpunkt (orange). Das ist die Menge, aus der die Pipeline auswählt.
      </Text>
      <Text size="sm" c="dimmed">
        Klick auf einen Punkt zeigt Rang, Score und was später mit ihm passiert.
      </Text>
      <Legend items={[{ color: '#6c757d', label: 'Kandidat' }]} />
    </Stack>
  );
}

function RankingPanel({ trace }: { trace: RouteTrace }) {
  const top = trace.candidates.slice(0, 10);
  const cosine = trace.rankingMethod === 'COSINE_SIMILARITY';
  return (
    <Stack gap="sm">
      <Title order={4}>2 · Ranking</Title>
      <Text size="sm">
        {cosine
          ? 'Jeder Kandidat erhält als Score die Cosine Similarity zwischen seinem Embedding und dem Profil des Teilnehmers.'
          : 'BASELINE kennt kein Profil: Der Score ist die Popularität, min-max-normalisiert über die Kandidaten.'}
      </Text>
      <Group gap="xs" wrap="nowrap">
        <Text size="xs">niedrig</Text>
        <div
          style={{
            flex: 1,
            height: 8,
            borderRadius: 4,
            background: 'linear-gradient(to right, rgb(198,219,239), rgb(8,48,107))',
          }}
        />
        <Text size="xs">hoch</Text>
      </Group>
      <Text fw={600} size="sm">
        Top 10
      </Text>
      <Table verticalSpacing={4} fz="sm">
        <Table.Tbody>
          {top.map((candidate) => (
            <Table.Tr key={candidate.poiId}>
              <Table.Td w={28}>{candidate.rank}</Table.Td>
              <Table.Td>
                {candidate.name ?? candidate.poiId}
                <Text size="xs" c="dimmed">
                  {CATEGORY_LABELS[candidate.category]}
                </Text>
              </Table.Td>
              <Table.Td ta="right">{candidate.score.toFixed(3)}</Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
    </Stack>
  );
}

function MmrPanel({
  trace,
  focusId,
  onFocus,
}: {
  trace: RouteTrace;
  focusId: string | null;
  onFocus: (id: string | null) => void;
}) {
  const selected = selectedCount(trace.candidates);
  const discarded = topDiscarded(trace.candidates, 8);
  return (
    <Stack gap="sm">
      <Title order={4}>3 · MMR-Auswahl</Title>
      <Text size="sm">
        MMR (λ = {trace.mmrLambda}) wählt aus {trace.candidates.length} Kandidaten höchstens{' '}
        {trace.mmrPoolSize} aus. Es bevorzugt hohe Scores, bestraft aber Ähnlichkeit zu bereits gewählten
        POIs. Gewählt: <b>{selected}</b>.
      </Text>
      <Legend
        items={[
          { color: '#1c7ed6', label: 'gewählt' },
          { color: '#adb5bd', label: 'verworfen' },
        ]}
      />
      <Text fw={600} size="sm">
        Verworfen trotz hohem Score
      </Text>
      <Text size="xs" c="dimmed">
        Zeile anklicken: gestrichelte Linie zum ähnlichsten gewählten POI.
      </Text>
      {discarded.length === 0 ? (
        <Text size="sm" c="dimmed">
          MMR hat nichts verworfen.
        </Text>
      ) : (
        <Stack gap={4}>
          {discarded.map((candidate) => (
            <DiscardedRow
              key={candidate.poiId}
              candidate={candidate}
              active={candidate.poiId === focusId}
              onClick={() => onFocus(candidate.poiId === focusId ? null : candidate.poiId)}
            />
          ))}
        </Stack>
      )}
    </Stack>
  );
}

function DiscardedRow({
  candidate,
  active,
  onClick,
}: {
  candidate: TraceCandidate;
  active: boolean;
  onClick: () => void;
}) {
  return (
    <UnstyledButton
      onClick={onClick}
      p={6}
      style={{
        borderRadius: 6,
        border: `1px solid ${active ? 'var(--mantine-color-orange-6)' : 'var(--mantine-color-gray-3)'}`,
      }}
    >
      <Text size="sm" fw={600}>
        #{candidate.rank} {candidate.name ?? candidate.poiId}
      </Text>
      {candidate.nearestSelectedName && (
        <Text size="xs" c="dimmed">
          ähnlich zu {candidate.nearestSelectedName} ({candidate.nearestSelectedSimilarity?.toFixed(2)})
        </Text>
      )}
    </UnstyledButton>
  );
}

function RoutePanel({ trace }: { trace: RouteTrace }) {
  const visited = visitedInOrder(trace.candidates);
  return (
    <Stack gap="sm">
      <Title order={4}>4 · Route</Title>
      <Text size="sm">
        Der Optimierer (OR-Tools) wählt aus den {selectedCount(trace.candidates)} MMR-Kandidaten die Stopps,
        die ins Zeitbudget passen und deren Score den Umweg rechtfertigt:{' '}
        <b>{visited.length} Stopps</b>.
      </Text>
      <Legend
        items={[
          { color: '#1c7ed6', label: 'besucht' },
          { color: '#74c0fc', label: 'gewählt, nicht besucht' },
          { color: '#ced4da', label: 'verworfen' },
        ]}
      />
      <Table verticalSpacing={4} fz="sm">
        <Table.Thead>
          <Table.Tr>
            <Table.Th>Stopp</Table.Th>
            <Table.Th>POI</Table.Th>
            <Table.Th ta="right">Rang</Table.Th>
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {visited.map((candidate) => (
            <Table.Tr key={candidate.poiId}>
              <Table.Td>{candidate.visitOrder}</Table.Td>
              <Table.Td>{candidate.name ?? candidate.poiId}</Table.Td>
              <Table.Td ta="right">
                {candidate.rank} <Text span size="xs" c="dimmed">({candidate.score.toFixed(2)})</Text>
              </Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
      <Alert color="gray" variant="light" title="Hinweis">
        Der Optimierer hat keinen Diversitätsterm: MMR sorgt nur für einen vielfältigen Kandidatenpool.
        Ähnliche POIs können trotzdem nacheinander auf der Route landen.
      </Alert>
    </Stack>
  );
}
