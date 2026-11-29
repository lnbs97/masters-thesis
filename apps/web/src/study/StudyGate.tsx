import { useEffect, useRef } from 'react';
import { Loader, Stack } from '@mantine/core';
import { CenteredMessage } from '../components/CenteredMessage';
import { ErrorNotice } from '../components/ErrorNotice';
import { StudyProgressHeader } from '../components/StudyProgressHeader';
import { blockTypeFor, phase, screenFor, type ScreenKind } from './steps';
import { useAdvance, useProgress } from './useProgress';
import type { StepScreenProps } from './screens/types';
import { WelcomeScreen } from './screens/WelcomeScreen';
import { SliderScreen } from './screens/SliderScreen';
import { SwipeScreen } from './screens/SwipeScreen';
import { RouteScreen } from './screens/RouteScreen';
import { QuestionnaireScreen } from './screens/QuestionnaireScreen';
import { ComparisonScreen } from './screens/ComparisonScreen';
import { FinishedScreen } from './screens/FinishedScreen';

function renderScreen(kind: ScreenKind, props: StepScreenProps) {
  switch (kind) {
    case 'welcome':
      return <WelcomeScreen {...props} />;
    case 'slider':
      return <SliderScreen {...props} />;
    case 'swipe':
      return <SwipeScreen {...props} />;
    case 'route':
      return <RouteScreen {...props} />;
    case 'questionnaire':
      return <QuestionnaireScreen {...props} />;
    case 'comparison':
      return <ComparisonScreen {...props} />;
    case 'finished':
      return <FinishedScreen />;
    default:
      return null;
  }
}

// Renders whichever screen the server's currentStep calls for. Screens never
// live at their own client route, so the browser Back button can't walk the
// protocol backwards.
export function StudyGate() {
  const { data: progress, isLoading, isError, error } = useProgress();
  const advance = useAdvance();
  const autoAdvancing = useRef(false);

  // A BASELINE block has no personalization step server-side; if one ever shows
  // up, quietly advance past it.
  const strayBaselinePersonalization =
    !!progress &&
    phase(progress.currentStep) === 'PERSONALIZATION' &&
    blockTypeFor(progress.currentStep) === 'BASELINE';

  useEffect(() => {
    if (strayBaselinePersonalization && progress && !autoAdvancing.current) {
      autoAdvancing.current = true;
      advance.mutate(
        { completedStep: progress.currentStep },
        {
          onSettled: () => {
            autoAdvancing.current = false;
          },
        }
      );
    }
  }, [strayBaselinePersonalization, progress, advance]);

  if (isLoading) {
    return (
      <CenteredMessage title="Wird geladen…">
        <Loader />
      </CenteredMessage>
    );
  }

  if (isError || !progress) {
    return (
      <CenteredMessage title="Dein Fortschritt konnte nicht geladen werden">
        <ErrorNotice error={error} />
      </CenteredMessage>
    );
  }

  if (strayBaselinePersonalization) {
    return (
      <CenteredMessage title="Einen Moment…">
        <Loader />
      </CenteredMessage>
    );
  }

  const props: StepScreenProps = {
    progress,
    onCompleted: (routeId?: string) => advance.mutate({ completedStep: progress.currentStep, routeId }),
    advancing: advance.isPending,
  };

  return (
    <Stack gap="md">
      <StudyProgressHeader progress={progress} />
      {renderScreen(screenFor(progress.currentStep), props)}
    </Stack>
  );
}
