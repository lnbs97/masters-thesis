import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { Button, Group, Stack, Text, Title } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { saveSliderValues } from '../../api/profiling';
import { errorMessage, POI_CATEGORIES } from '../../api/types';
import {
  CategorySliders,
  DEFAULT_SLIDER_VALUES,
  type SliderValues,
} from '../../components/CategorySliders';
import type { StepScreenProps } from './types';

export function SliderScreen({ onCompleted, advancing }: StepScreenProps) {
  const [values, setValues] = useState<SliderValues>(DEFAULT_SLIDER_VALUES);

  const save = useMutation({
    // Backend expects exactly one value per category, on a 0..1 scale.
    mutationFn: () =>
      saveSliderValues(
        POI_CATEGORIES.map((category) => ({ category, value: values[category] / 100 })),
      ),
    onSuccess: () => onCompleted(),
    onError: (error) => notifications.show({ color: 'red', message: errorMessage(error) }),
  });

  // All sliders at 0 would give a zero profile, and with it an arbitrary route.
  const hasInterest = POI_CATEGORIES.some((category) => values[category] > 0);

  return (
    <Stack gap="lg" maw={760}>
      <Title order={2}>Deine Interessen</Title>
      <Text c="dimmed">
        Stelle ein, wie sehr du dich für diese Art von Ort interessierst. Kategorien, die dich
        nicht interessieren, kannst du auf 0 lassen. Mindestens ein Regler muss über 0 stehen.
      </Text>
      <CategorySliders values={values} onChange={setValues} />
      <Group justify="flex-end">
        <Button
          size="md"
          onClick={() => save.mutate()}
          disabled={!hasInterest}
          loading={save.isPending || advancing}
        >
          Weiter
        </Button>
      </Group>
    </Stack>
  );
}
