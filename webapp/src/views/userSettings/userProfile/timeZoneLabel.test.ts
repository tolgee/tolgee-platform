import { describe, expect, it } from 'vitest';
import { timeZoneLabel } from 'tg.views/userSettings/userProfile/timeZoneLabel';

const winter = new Date('2026-01-15T12:00:00Z');
const summer = new Date('2026-07-15T12:00:00Z');

describe('timeZoneLabel', () => {
  it('shows a positive offset', () => {
    expect(timeZoneLabel('Europe/Prague', winter)).toBe(
      '(UTC+01:00) Europe/Prague'
    );
  });

  it('shows the offset in daylight saving time', () => {
    expect(timeZoneLabel('Europe/Prague', summer)).toBe(
      '(UTC+02:00) Europe/Prague'
    );
  });

  it('shows a negative offset', () => {
    expect(timeZoneLabel('America/New_York', winter)).toBe(
      '(UTC-05:00) America/New_York'
    );
  });

  it('shows a zero offset with a sign', () => {
    expect(timeZoneLabel('UTC', winter)).toBe('(UTC+00:00) UTC');
  });

  it('shows half-hour offsets', () => {
    expect(timeZoneLabel('Asia/Kolkata', winter)).toBe(
      '(UTC+05:30) Asia/Kolkata'
    );
  });
});
