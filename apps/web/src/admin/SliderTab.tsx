import { Group, Progress, Stack, Text } from '@mantine/core';
import type { SliderValue } from '../api/adminTypes';
import { CATEGORY_COLORS, CATEGORY_LABELS } from './labels';

export function SliderTab({ values }: { values: SliderValue[] }) {
  if (values.length === 0) return <Text c="dimmed">Noch keine Slider-Werte.</Text>;

  return (
    <Stack maw={560}>
      {values.map(({ category, value }) => {
        // The interface shows 0 to 100, the backend stores 0 to 1.
        const percent = Math.round(value * 100);
        return (
          <Stack key={category} gap={4}>
            <Group justify="space-between">
              <Text size="sm" fw={600}>
                {CATEGORY_LABELS[category]}
              </Text>
              <Text size="sm">{percent}</Text>
            </Group>
            <Progress
              value={percent}
              color={CATEGORY_COLORS[category]}
              aria-label={CATEGORY_LABELS[category]}
            />
          </Stack>
        );
      })}
    </Stack>
  );
}
