import { useState } from 'react';
import { Badge, Card, Group, Image, SegmentedControl, SimpleGrid, Stack, Text } from '@mantine/core';
import type { SwipeEntry } from '../api/adminTypes';
import { CATEGORY_LABELS } from './labels';

type Filter = 'ALL' | 'LIKE' | 'DISLIKE';

export function SwipesTab({ swipes }: { swipes: SwipeEntry[] }) {
  const [filter, setFilter] = useState<Filter>('ALL');
  if (swipes.length === 0) return <Text c="dimmed">Keine Swipes vorhanden.</Text>;

  const likes = swipes.filter((swipe) => swipe.type === 'LIKE').length;
  const visible = filter === 'ALL' ? swipes : swipes.filter((swipe) => swipe.type === filter);

  return (
    <Stack>
      <Group justify="space-between">
        <SegmentedControl
          value={filter}
          onChange={(value) => setFilter(value as Filter)}
          data={[
            { value: 'ALL', label: `Alle (${swipes.length})` },
            { value: 'LIKE', label: `Likes (${likes})` },
            { value: 'DISLIKE', label: `Dislikes (${swipes.length - likes})` },
          ]}
        />
        <Text size="sm" c="dimmed">
          In Swipe-Reihenfolge
        </Text>
      </Group>
      <SimpleGrid cols={{ base: 2, sm: 3, md: 5 }}>
        {visible.map((swipe) => (
          <SwipeCard key={swipe.position} swipe={swipe} />
        ))}
      </SimpleGrid>
    </Stack>
  );
}

function SwipeCard({ swipe }: { swipe: SwipeEntry }) {
  const liked = swipe.type === 'LIKE';
  return (
    <Card withBorder padding="xs" style={{ borderColor: liked ? 'var(--mantine-color-green-5)' : undefined }}>
      <Card.Section>
        {swipe.photoUrl ? (
          <Image src={swipe.photoUrl} h={110} alt="" />
        ) : (
          <div style={{ height: 110, background: 'var(--mantine-color-gray-1)' }} />
        )}
      </Card.Section>
      <Stack gap={4} mt="xs">
        <Text size="sm" fw={600} lineClamp={2}>
          {swipe.position}. {swipe.poiName ?? swipe.poiId}
        </Text>
        <Group justify="space-between" gap={4}>
          {swipe.category && (
            <Text size="xs" c="dimmed">
              {CATEGORY_LABELS[swipe.category]}
            </Text>
          )}
          <Badge color={liked ? 'green' : 'red'} variant="light" size="sm">
            {liked ? 'Like' : 'Dislike'}
          </Badge>
        </Group>
      </Stack>
    </Card>
  );
}
