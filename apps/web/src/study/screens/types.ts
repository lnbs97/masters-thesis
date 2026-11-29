import type { ProgressResponse } from '../../api/types';

export interface StepScreenProps {
  progress: ProgressResponse;
  // Advance past the current step (saves this screen's work first where
  // relevant). RouteScreen passes the shown route's id so it can be linked to
  // this study block; other screens call it with no argument.
  onCompleted: (routeId?: string) => void;
  advancing: boolean;
}
