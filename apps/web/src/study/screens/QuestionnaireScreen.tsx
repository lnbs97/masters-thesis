import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import {
  Button,
  Center,
  Grid,
  Group,
  Loader,
  Radio,
  ScrollArea,
  Stack,
  Text,
  Title,
} from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { saveQuestionnaireResponse } from '../../api/research';
import { errorMessage, type QuestionnaireItem } from '../../api/types';
import { RouteMap } from '../../components/RouteMap';
import { WaypointList } from '../../components/WaypointList';
import { ErrorNotice } from '../../components/ErrorNotice';
import { useBlockRoute } from '../useBlockRoute';
import type { StepScreenProps } from './types';

// The 7 ResQue-derived items, German wording verbatim from
// apps/thesis/content/05_study/02_questionnaire.md - a validated instrument,
// not to be paraphrased. Asked identically in every phase, including
// Baseline: items 4/5 scoring low there is an intentional manipulation check.
const ITEMS: { item: QuestionnaireItem; text: string }[] = [
  { item: 'MATCHES_INTERESTS', text: 'Die Route entspricht meinen Interessen.' },
  {
    item: 'NOVELTY',
    text: 'Die Route hat mir Sehenswürdigkeiten gezeigt, die ich vorher nicht kannte.',
  },
  {
    item: 'TRUST',
    text: 'Ich bin zuversichtlich, dass sich die Sehenswürdigkeiten auf dieser Route lohnen.',
  },
  {
    item: 'INTERACTION_ADEQUACY',
    text: 'Das System erlaubt es mir, ihm mitzuteilen, was mir gefällt oder nicht gefällt.',
  },
  {
    item: 'PERCEIVED_CONTROL',
    text: 'Ich habe das Gefühl, die Kontrolle über die Anpassung meines Präferenzprofils zu haben.',
  },
  { item: 'SATISFACTION', text: 'Insgesamt bin ich mit dieser Route zufrieden.' },
  {
    item: 'BEHAVIORAL_INTENTION',
    text: 'Ich würde diese Route für einen echten Sightseeing-Trip nutzen.',
  },
];

type Answers = Record<QuestionnaireItem, number | null>;

const EMPTY_ANSWERS: Answers = ITEMS.reduce(
  (acc, { item }) => ({ ...acc, [item]: null }),
  {} as Answers,
);

export function QuestionnaireScreen({ progress, onCompleted, advancing }: StepScreenProps) {
  const { travelVerb, routeQuery } = useBlockRoute(progress);
  const [answers, setAnswers] = useState<Answers>(EMPTY_ANSWERS);

  const allAnswered = ITEMS.every(({ item }) => answers[item] !== null);

  const save = useMutation({
    mutationFn: () =>
      saveQuestionnaireResponse(
        ITEMS.map(({ item }) => ({ item, value: answers[item] as number })),
      ),
    onSuccess: () => onCompleted(),
    onError: (error) => notifications.show({ color: 'red', message: errorMessage(error) }),
  });

  if (routeQuery.isLoading) {
    return (
      <Center mih={420}>
        <Loader />
      </Center>
    );
  }
  if (routeQuery.isError || !routeQuery.data) {
    return <ErrorNotice error={routeQuery.error} title="Route konnte nicht geladen werden" />;
  }

  const route = routeQuery.data;
  const km = Math.round(route.totalTripDistanceMeters / 100) / 10;

  return (
    <Stack gap="xl">
      <Stack gap="lg">
        <Title order={2}>Deine Einschätzung dieser Route</Title>
        <Grid gutter="xl">
          <Grid.Col span={7}>
            <RouteMap
              height={480}
              legs={route.legs}
              waypoints={route.waypoints}
              start={route.startLocation}
            />
          </Grid.Col>
          <Grid.Col span={5}>
            <ScrollArea.Autosize mah={480}>
              {route.waypoints.length === 0 ? (
                <Text c="dimmed">Für diese Route wurden keine Stopps erstellt.</Text>
              ) : (
                <>
                  <Text size="sm" c="dimmed" mb="sm">
                    {route.waypoints.length} Stopps · {km} km · {route.actualTripDurationMinutes}{' '}
                    Min gesamt
                  </Text>
                  <WaypointList waypoints={route.waypoints} legs={route.legs} travelVerb={travelVerb} />
                </>
              )}
            </ScrollArea.Autosize>
          </Grid.Col>
        </Grid>
      </Stack>

      <Stack gap="md" maw={760}>
        <Text c="dimmed">
          Bitte gib für jede Aussage an, wie sehr du zustimmst. 1 = stimme überhaupt nicht
          zu, 5 = stimme voll und ganz zu.
        </Text>
        {ITEMS.map(({ item, text }) => (
          <Radio.Group
            key={item}
            label={text}
            value={answers[item] === null ? undefined : String(answers[item])}
            onChange={(value) => setAnswers((current) => ({ ...current, [item]: Number(value) }))}
          >
            <Group mt={4}>
              {[1, 2, 3, 4, 5].map((n) => (
                <Radio key={n} value={String(n)} label={String(n)} />
              ))}
            </Group>
          </Radio.Group>
        ))}
      </Stack>

      <Group justify="flex-end">
        <Button
          size="md"
          disabled={!allAnswered}
          loading={save.isPending || advancing}
          onClick={() => save.mutate()}
        >
          Weiter
        </Button>
      </Group>
    </Stack>
  );
}
