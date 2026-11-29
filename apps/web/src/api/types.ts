// Hand-written mirrors of the backend DTOs. Keep in sync with:
//   research/infrastructure/api/{InviteController,ResearchController}.kt
//   userprofiling/infrastructure/api/UserProfilingController.kt
//   poicatalog/infrastructure/api/PoiController.kt
//   tripplanning/infrastructure/api/TripPlanningController.kt
//   web/ApiExceptionHandler.kt

export type StudyStep =
  | 'WELCOME'
  | 'BLOCK_1_PERSONALIZATION'
  | 'BLOCK_1_ROUTE'
  | 'BLOCK_1_QUESTIONNAIRE'
  | 'BLOCK_2_PERSONALIZATION'
  | 'BLOCK_2_ROUTE'
  | 'BLOCK_2_QUESTIONNAIRE'
  | 'BLOCK_3_PERSONALIZATION'
  | 'BLOCK_3_ROUTE'
  | 'BLOCK_3_QUESTIONNAIRE'
  | 'FINAL_COMPARISON'
  | 'FINISHED';

export type BlockType = 'BASELINE' | 'SLIDER' | 'SWIPE';

// UserProfileType on the backend; BASELINE routes rank by popularity.
export type ProfileType = 'SWIPE' | 'SLIDER' | 'BASELINE';

export type PoiCategory =
  | 'NATURE'
  | 'ART'
  | 'HISTORY'
  | 'ARCHITECTURE'
  | 'RELIGION'
  | 'LEISURE'
  | 'GASTRONOMY'
  | 'URBAN_LIFE';

export const POI_CATEGORIES: readonly PoiCategory[] = [
  'NATURE',
  'ART',
  'HISTORY',
  'ARCHITECTURE',
  'RELIGION',
  'LEISURE',
  'GASTRONOMY',
  'URBAN_LIFE',
];

export type TransportMode = 'FOOT' | 'BICYCLE' | 'CAR';

// The 7 ResQue-derived constructs from the post-phase questionnaire
// (see apps/thesis/content/05_study/02_questionnaire.md). Mirrors
// QuestionnaireItem on the backend.
export type QuestionnaireItem =
  | 'MATCHES_INTERESTS'
  | 'NOVELTY'
  | 'TRUST'
  | 'INTERACTION_ADEQUACY'
  | 'PERCEIVED_CONTROL'
  | 'SATISFACTION'
  | 'BEHAVIORAL_INTENTION';

export interface QuestionnaireItemAnswer {
  item: QuestionnaireItem;
  value: number;
}

export type SwipeType = 'LIKE' | 'DISLIKE';

export interface ProgressResponse {
  currentStep: StudyStep;
  completedSteps: StudyStep[];
}

export interface RedeemResponse {
  currentStep: StudyStep;
}

export interface TripConfiguration {
  latitude: number;
  longitude: number;
  radiusMeters: number;
  transportMode: TransportMode;
  durationMinutes: number;
}

export interface PoiSummary {
  id: string;
  displayName: string | null;
  category: PoiCategory;
  latitude: number;
  longitude: number;
  popularityScore: number;
  visitDurationMinutes: number | null;
  description: string | null;
  photoUrl: string | null;
  photoAttribution: string | null;
}

export interface CategorySliderValue {
  category: PoiCategory;
  value: number;
}

export interface WaypointResponse {
  name: string;
  photo: string | null;
  description: string | null;
  latitude: number;
  longitude: number;
  estimatedArrival: string;
  visitDurationMinutes: number;
}

export interface LegResponse {
  fromWaypointIndex: number | null;
  toWaypointIndex: number | null;
  distanceMeters: number;
  travelDurationMinutes: number;
  // Encoded polyline, precision 5 (OSRM default). May be null in theory.
  geometry: string | null;
}

export interface LocationResponse {
  latitude: number;
  longitude: number;
}

export interface GenerateRouteResponse {
  routeId: string;
  waypoints: WaypointResponse[];
  legs: LegResponse[];
  startLocation: LocationResponse;
  endLocation: LocationResponse;
  startTime: string;
  finishTime: string;
  actualTripDurationMinutes: number;
  totalTripDistanceMeters: number;
}

// { error, message } for handled domain errors; Spring's default body otherwise.
export class ApiError extends Error {
  readonly status: number;
  readonly code: string | undefined;

  constructor(status: number, code: string | undefined, message: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
  }
}

export function errorMessage(error: unknown): string {
  if (error instanceof Error) return error.message;
  return 'Etwas ist schiefgelaufen.';
}
