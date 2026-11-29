import { describe, expect, it } from 'vitest';
import { formatDateTime, formatDuration, formatGenerationTime, shortId, stepLabel } from './labels';

describe('labels', () => {
  it('names block steps by block and phase', () => {
    expect(stepLabel('BLOCK_2_QUESTIONNAIRE')).toBe('Block 2 · Fragebogen');
    expect(stepLabel('BLOCK_1_PERSONALIZATION')).toBe('Block 1 · Personalisierung');
  });

  it('names the non-block steps', () => {
    expect(stepLabel('WELCOME')).toBe('Willkommen');
    expect(stepLabel('FINAL_COMPARISON')).toBe('Abschlussvergleich');
    expect(stepLabel('FINISHED')).toBe('Abgeschlossen');
  });

  it('shortens participant ids to 8 characters', () => {
    expect(shortId('3f2b1c9e-aaaa-bbbb-cccc-111122223333')).toBe('3f2b1c9e');
  });

  it('formats a step duration in minutes and seconds', () => {
    expect(formatDuration(125)).toBe('2:05 min');
    expect(formatDuration(59)).toBe('0:59 min');
    expect(formatDuration(null)).toBe('–');
  });

  it('formats a generation time in seconds', () => {
    expect(formatGenerationTime(5230)).toBe('5,2 s');
  });

  it('shows a dash for a missing or invalid date', () => {
    expect(formatDateTime(null)).toBe('–');
    expect(formatDateTime('not a date')).toBe('–');
  });
});
