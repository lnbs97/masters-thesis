import { useNavigate } from 'react-router-dom';
import { Badge, Group, Loader, Progress, Stack, Table, Text, Title } from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { getParticipants } from '../api/admin';
import type { ParticipantSummary } from '../api/adminTypes';
import { ErrorNotice } from '../components/ErrorNotice';
import { BLOCK_ORDER } from '../study/steps';
import { useAdminSecret } from './adminSession';
import { BLOCK_COLORS, BLOCK_LABELS, formatDateTime, shortId, stepLabel } from './labels';

export function ParticipantsPage() {
  const secret = useAdminSecret();
  const navigate = useNavigate();
  const query = useQuery({
    queryKey: ['admin', 'participants'],
    queryFn: () => getParticipants(secret ?? ''),
    enabled: secret !== null,
  });

  if (query.isPending) return <Loader />;
  if (query.isError) return <ErrorNotice error={query.error} />;

  const participants = query.data;
  const finished = participants.filter((p) => p.currentStep === 'FINISHED').length;

  return (
    <Stack>
      <Group justify="space-between" align="baseline">
        <Title order={2}>Teilnehmer</Title>
        <Text c="dimmed">
          {participants.length} Einladungen · {finished} abgeschlossen
        </Text>
      </Group>
      <Table highlightOnHover verticalSpacing="sm">
        <Table.Thead>
          <Table.Tr>
            <Table.Th>Teilnehmer</Table.Th>
            <Table.Th>Stand</Table.Th>
            <Table.Th>Fortschritt</Table.Th>
            <Table.Th>Reihenfolge</Table.Th>
            <Table.Th>Eingeladen</Table.Th>
            <Table.Th>Abgeschlossen</Table.Th>
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {participants.map((participant) => (
            <ParticipantRow
              key={participant.id}
              participant={participant}
              onOpen={() => navigate(`/admin/participants/${participant.id}`)}
            />
          ))}
        </Table.Tbody>
      </Table>
      {participants.length === 0 && <Text c="dimmed">Noch keine Teilnehmer eingeladen.</Text>}
    </Stack>
  );
}

function ParticipantRow({
  participant,
  onOpen,
}: {
  participant: ParticipantSummary;
  onOpen: () => void;
}) {
  const percent = (participant.completedStepCount / participant.totalStepCount) * 100;
  return (
    <Table.Tr onClick={onOpen} style={{ cursor: 'pointer' }}>
      <Table.Td>
        <Text fw={600}>{participant.label ?? 'ohne Label'}</Text>
        <Text size="xs" c="dimmed" ff="monospace">
          {shortId(participant.id)}
        </Text>
      </Table.Td>
      <Table.Td>
        {participant.tokenStatus === 'ISSUED' ? (
          <Badge color="gray" variant="light">
            Einladung offen
          </Badge>
        ) : (
          <Text size="sm">{stepLabel(participant.currentStep)}</Text>
        )}
      </Table.Td>
      <Table.Td w={160}>
        <Progress value={percent} color={percent >= 100 ? 'green' : 'blue'} />
      </Table.Td>
      <Table.Td>
        <Group gap={4}>
          {BLOCK_ORDER.map((block) => (
            <Badge key={block} color={BLOCK_COLORS[block]} variant="light" size="sm">
              {BLOCK_LABELS[block]}
            </Badge>
          ))}
        </Group>
      </Table.Td>
      <Table.Td>{formatDateTime(participant.createdAt)}</Table.Td>
      <Table.Td>{formatDateTime(participant.completedAt)}</Table.Td>
    </Table.Tr>
  );
}
