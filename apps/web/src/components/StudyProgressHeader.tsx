import { Badge, Group, Progress, Text } from '@mantine/core';
import type { ProgressResponse } from '../api/types';
import { BLOCK_ORDER, fullStepSequence, stepHeadline } from '../study/steps';

export function StudyProgressHeader({ progress }: { progress: ProgressResponse }) {
  const sequence = fullStepSequence();
  const index = Math.max(0, sequence.indexOf(progress.currentStep));
  const percent = Math.round((index / (sequence.length - 1)) * 100);

  return (
    <Group justify="space-between" wrap="nowrap" w="100%" px="md" py="xs">
      <Text fw={600}>{stepHeadline(progress.currentStep)}</Text>
      <Progress value={percent} w={280} aria-label="Studienfortschritt" />
      <Group gap="xs">
        {BLOCK_ORDER.map((block, i) => (
          <Badge
            key={i}
            variant={i + 1 === (indexBlock(index, sequence) ?? 0) ? 'filled' : 'light'}
            color="gray"
          >
            {block}
          </Badge>
        ))}
      </Group>
    </Group>
  );
}

function indexBlock(stepIndex: number, sequence: string[]): number | null {
  const step = sequence[stepIndex];
  const match = /^BLOCK_(\d)_/.exec(step ?? '');
  return match ? Number(match[1]) : null;
}
