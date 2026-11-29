import { SimpleGrid, Slider, Stack, Text } from '@mantine/core';
import type { PoiCategory } from '../api/types';
import { POI_CATEGORIES } from '../api/types';
import { CATEGORY_LABELS } from '../study/categoryLabels';

export type SliderValues = Record<PoiCategory, number>;

// 0 is the neutral value of the profile formula: a slider that is not moved adds nothing.
export const DEFAULT_SLIDER_VALUES: SliderValues = POI_CATEGORIES.reduce(
  (acc, category) => ({ ...acc, [category]: 0 }),
  {} as SliderValues,
);

interface CategorySlidersProps {
  values: SliderValues;
  onChange: (values: SliderValues) => void;
}

// 0-100 in the UI; the caller converts to the 0..1 the backend expects.
export function CategorySliders({ values, onChange }: CategorySlidersProps) {
  return (
    <SimpleGrid cols={2} spacing="xl" verticalSpacing="lg">
      {POI_CATEGORIES.map((category) => (
        <Stack key={category} gap={4}>
          <Text size="sm" fw={600}>
            {CATEGORY_LABELS[category]}: {values[category]}
          </Text>
          <Slider
            value={values[category]}
            onChange={(value) => onChange({ ...values, [category]: value })}
            min={0}
            max={100}
            step={1}
            label={null}
            aria-label={CATEGORY_LABELS[category]}
          />
        </Stack>
      ))}
    </SimpleGrid>
  );
}
