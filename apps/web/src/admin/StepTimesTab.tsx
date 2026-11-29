import { Badge, Group, Stack, Table, Text } from '@mantine/core';
import type { StepTime } from '../api/adminTypes';
import { blockTypeFor, phase } from '../study/steps';
import { BLOCK_COLORS, BLOCK_LABELS, formatDateTime, formatDuration, stepLabel } from './labels';

export function StepTimesTab({ steps }: { steps: StepTime[] }) {
  if (steps.length === 0) return <Text c="dimmed">Noch keine abgeschlossenen Schritte.</Text>;

  const total = steps.reduce((sum, step) => sum + (step.durationSeconds ?? 0), 0);
  const elicitation = steps.filter((step) => phase(step.step) === 'PERSONALIZATION');

  return (
    <Stack maw={720}>
      <Group gap="xs">
        {elicitation.map((step) => {
          const block = blockTypeFor(step.step);
          return (
            block && (
              <Badge key={step.step} color={BLOCK_COLORS[block]} variant="light">
                {BLOCK_LABELS[block]}: {formatDuration(step.durationSeconds)}
              </Badge>
            )
          );
        })}
        <Badge variant="outline" color="gray">
          Gesamt: {formatDuration(total)}
        </Badge>
      </Group>
      <Table verticalSpacing="sm">
        <Table.Thead>
          <Table.Tr>
            <Table.Th>Schritt</Table.Th>
            <Table.Th>Dauer</Table.Th>
            <Table.Th>Abgeschlossen</Table.Th>
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {steps.map((step) => {
            const weight = phase(step.step) === 'PERSONALIZATION' ? 600 : undefined;
            return (
              <Table.Tr key={step.step}>
                <Table.Td fw={weight}>{stepLabel(step.step)}</Table.Td>
                <Table.Td fw={weight}>{formatDuration(step.durationSeconds)}</Table.Td>
                <Table.Td>{formatDateTime(step.completedAt)}</Table.Td>
              </Table.Tr>
            );
          })}
        </Table.Tbody>
      </Table>
      <Text c="dimmed" size="sm">
        Dauer: Zeit seit dem Abschluss des vorherigen Schritts, also inklusive Anleitung und lautem
        Denken.
      </Text>
    </Stack>
  );
}
