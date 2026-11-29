import { Link, useParams } from 'react-router-dom';
import { Anchor, Badge, Group, Loader, Stack, Tabs, Text, Title } from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { getParticipant } from '../api/admin';
import { ErrorNotice } from '../components/ErrorNotice';
import { BLOCK_ORDER } from '../study/steps';
import { useAdminSecret } from './adminSession';
import { BLOCK_COLORS, BLOCK_LABELS, shortId, stepLabel } from './labels';
import { QuestionnaireTab } from './QuestionnaireTab';
import { RoutesTab } from './RoutesTab';
import { SliderTab } from './SliderTab';
import { StepTimesTab } from './StepTimesTab';
import { SwipesTab } from './SwipesTab';

export function ParticipantDetailPage() {
  const { id = '' } = useParams();
  const secret = useAdminSecret();
  const query = useQuery({
    queryKey: ['admin', 'participant', id],
    queryFn: () => getParticipant(secret ?? '', id),
    enabled: secret !== null,
  });

  if (query.isPending) return <Loader />;
  if (query.isError) return <ErrorNotice error={query.error} />;

  const { participant, swipes, sliderValues, questionnaire, routes, stepTimes } = query.data;

  return (
    <Stack>
      <Anchor component={Link} to="/admin/participants" size="sm">
        ← Alle Teilnehmer
      </Anchor>
      <Group justify="space-between" align="baseline">
        <Title order={2}>
          {participant.label ?? 'Teilnehmer'}{' '}
          <Text span c="dimmed" ff="monospace" fz="md">
            {shortId(participant.id)}
          </Text>
        </Title>
        <Group gap="xs">
          {BLOCK_ORDER.map((block, index) => (
            <Badge key={block} color={BLOCK_COLORS[block]} variant="light">
              {index + 1}. {BLOCK_LABELS[block]}
            </Badge>
          ))}
          <Badge variant="outline" color="gray">
            {stepLabel(participant.currentStep)}
          </Badge>
        </Group>
      </Group>

      <Tabs defaultValue="swipes" keepMounted={false}>
        <Tabs.List>
          <Tabs.Tab value="swipes">Swipes ({swipes.length})</Tabs.Tab>
          <Tabs.Tab value="slider">Slider</Tabs.Tab>
          <Tabs.Tab value="questionnaire">Fragebogen ({questionnaire.length}/3)</Tabs.Tab>
          <Tabs.Tab value="routes">Routen ({routes.length}/3)</Tabs.Tab>
          <Tabs.Tab value="times">Zeiten</Tabs.Tab>
        </Tabs.List>
        <Tabs.Panel value="swipes" pt="md">
          <SwipesTab swipes={swipes} />
        </Tabs.Panel>
        <Tabs.Panel value="slider" pt="md">
          <SliderTab values={sliderValues} />
        </Tabs.Panel>
        <Tabs.Panel value="questionnaire" pt="md">
          <QuestionnaireTab blocks={questionnaire} />
        </Tabs.Panel>
        <Tabs.Panel value="routes" pt="md">
          <RoutesTab routes={routes} />
        </Tabs.Panel>
        <Tabs.Panel value="times" pt="md">
          <StepTimesTab steps={stepTimes} />
        </Tabs.Panel>
      </Tabs>
    </Stack>
  );
}
