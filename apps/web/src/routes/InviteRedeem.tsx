import { useEffect } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Navigate, useNavigate, useParams } from 'react-router-dom';
import { Loader } from '@mantine/core';
import { redeemInvite } from '../api/research';
import { resetStudyState } from '../study/session';
import { CenteredMessage } from '../components/CenteredMessage';
import { errorMessage } from '../api/types';

// Redeems the invite token exactly once (React Query dedupes/caches the call, so
// StrictMode's double-mount doesn't fire a second POST that would 409), then
// hands off to the study gate.
export function InviteRedeem() {
  const { token } = useParams<{ token: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const { data, isError, error, isLoading } = useQuery({
    queryKey: ['redeem', token],
    queryFn: () => redeemInvite(token as string),
    enabled: Boolean(token),
    retry: false,
    staleTime: Infinity,
    gcTime: Infinity,
  });

  useEffect(() => {
    if (data) {
      // New participant on this cookie - drop any state cached from a prior run.
      resetStudyState(queryClient);
      navigate('/study', { replace: true });
    }
  }, [data, navigate, queryClient]);

  if (!token) return <Navigate to="/" replace />;

  if (isError) {
    return (
      <CenteredMessage title="Dieser Link kann nicht verwendet werden">
        {errorMessage(error)}
      </CenteredMessage>
    );
  }

  return (
    <CenteredMessage title={isLoading ? 'Deine Sitzung wird gestartet…' : 'Weiterleitung…'}>
      <Loader />
    </CenteredMessage>
  );
}
