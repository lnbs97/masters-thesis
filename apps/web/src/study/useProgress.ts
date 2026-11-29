import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { advance, getProgress } from '../api/research';
import type { ProgressResponse, StudyStep } from '../api/types';

export const PROGRESS_KEY = ['progress'] as const;

export function useProgress() {
  return useQuery<ProgressResponse>({ queryKey: PROGRESS_KEY, queryFn: getProgress });
}

export function useAdvance() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ completedStep, routeId }: { completedStep: StudyStep; routeId?: string }) =>
      advance(completedStep, routeId),
    onSuccess: (progress) => {
      queryClient.setQueryData(PROGRESS_KEY, progress);
    },
    onError: () => {
      // 409 UNEXPECTED_STEP means this client's view was stale - refetch and let
      // the gate re-render whatever the server now says is current. (401 is
      // handled globally in queryClient.ts.)
      void queryClient.invalidateQueries({ queryKey: PROGRESS_KEY });
    },
  });
}
