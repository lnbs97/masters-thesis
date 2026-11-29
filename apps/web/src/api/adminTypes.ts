// Hand-written mirrors of the admin DTOs. Keep in sync with
//   admin/infrastructure/api/AdminController.kt
import type {
  BlockType,
  GenerateRouteResponse,
  PoiCategory,
  ProfileType,
  QuestionnaireItem,
  StudyStep,
  SwipeType,
  TransportMode,
} from './types';

export type TokenStatus = 'ISSUED' | 'USED' | 'EXPIRED';

export interface ParticipantSummary {
  id: string;
  label: string | null;
  tokenStatus: TokenStatus;
  currentStep: StudyStep;
  completedStepCount: number;
  totalStepCount: number;
  createdAt: string;
  completedAt: string | null;
}

export interface SwipeEntry {
  position: number;
  poiId: string;
  poiName: string | null;
  category: PoiCategory | null;
  photoUrl: string | null;
  type: SwipeType;
  swipedAt: string;
}

export interface QuestionnaireBlock {
  blockPosition: number;
  blockType: BlockType;
  answers: { item: QuestionnaireItem; value: number }[];
  submittedAt: string;
}

export interface BlockRoute {
  blockPosition: number;
  blockType: BlockType;
  profileType: ProfileType;
  radiusMeters: number;
  transportMode: TransportMode;
  durationMinutes: number;
  generationMillis: number | null;
  route: GenerateRouteResponse;
}

export interface SliderValue {
  category: PoiCategory;
  value: number;
}

export interface StepTime {
  step: StudyStep;
  completedAt: string;
  durationSeconds: number | null;
}

export interface ParticipantDetail {
  participant: ParticipantSummary;
  swipes: SwipeEntry[];
  sliderValues: SliderValue[];
  questionnaire: QuestionnaireBlock[];
  routes: BlockRoute[];
  stepTimes: StepTime[];
}

export interface PoiMarker {
  id: string;
  displayName: string | null;
  category: PoiCategory;
  latitude: number;
  longitude: number;
  popularityScore: number;
  visitDurationMinutes: number | null;
}

export interface PoiDetail {
  marker: PoiMarker;
  description: string | null;
  photoUrl: string | null;
  photoAttribution: string | null;
}

export type RankingMethod = 'COSINE_SIMILARITY' | 'POPULARITY';

export interface TraceCandidate {
  poiId: string;
  name: string | null;
  category: PoiCategory;
  latitude: number;
  longitude: number;
  rank: number;
  score: number;
  // null: MMR discarded the candidate.
  mmrOrder: number | null;
  // null: the final route does not visit the candidate.
  visitOrder: number | null;
  // Set for MMR-discarded candidates only.
  nearestSelectedPoiId: string | null;
  nearestSelectedName: string | null;
  nearestSelectedSimilarity: number | null;
}

export interface RouteTrace {
  routeId: string;
  participantId: string | null;
  blockPosition: number | null;
  blockType: BlockType | null;
  profileType: ProfileType;
  rankingMethod: RankingMethod;
  mmrLambda: number;
  mmrPoolSize: number;
  radiusMeters: number;
  generationMillis: number | null;
  candidates: TraceCandidate[];
  route: GenerateRouteResponse;
}
