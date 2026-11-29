import { useQuery } from '@tanstack/react-query';
import { Navigate } from 'react-router-dom';
import { Loader } from '@mantine/core';
import { getProgress } from '../api/research';
import { PROGRESS_KEY } from '../study/useProgress';
import { CenteredMessage } from '../components/CenteredMessage';

// Landed here without following an invite link. If a session happens to be live,
// jump straight into the study; otherwise explain that a link is needed.
export function Landing() {
  const { data, isLoading } = useQuery({
    queryKey: PROGRESS_KEY,
    queryFn: getProgress,
    retry: false,
  });

  if (isLoading) {
    return (
      <CenteredMessage title="Wird geladen…">
        <Loader />
      </CenteredMessage>
    );
  }

  if (data) return <Navigate to="/study" replace />;

  return (
    <CenteredMessage title="Swipesight-Studie">
      Bitte öffne den persönlichen Einladungslink, den du vom Studienteam erhalten hast, um
      zu beginnen.
    </CenteredMessage>
  );
}
