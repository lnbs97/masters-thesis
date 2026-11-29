import type { QuestionnaireBlock } from '../api/adminTypes';
import type { QuestionnaireItem } from '../api/types';

export function valueFor(block: QuestionnaireBlock, item: QuestionnaireItem): number | null {
  return block.answers.find((answer) => answer.item === item)?.value ?? null;
}
