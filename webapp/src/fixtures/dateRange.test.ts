import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  addDayToRange,
  decodeDateRange,
  encodeDateRange,
  getCalendarMonths,
  resolveDateRange,
} from 'tg.fixtures/dateRange';

describe('date range', () => {
  const time = (year: number, month: number, day = 1) =>
    new Date(year, month, day).getTime();

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date(2026, 0, 1, 15, 30));
  });
  afterEach(() => {
    vi.useRealTimers();
  });

  it('includes the whole last day of a custom range', () => {
    const value = decodeDateRange('2025-03-29_2025-03-30');
    expect(encodeDateRange(value)).toBe('2025-03-29_2025-03-30');
    expect(resolveDateRange(value)).toEqual({
      from: time(2025, 2, 29),
      to: time(2025, 2, 31),
    });
  });

  it('crosses the start of the year', () => {
    expect(resolveDateRange({ preset: 'YESTERDAY' })).toEqual({
      from: time(2025, 11, 31),
      to: time(2026, 0),
    });
    expect(resolveDateRange({ preset: 'LAST_MONTH' })).toEqual({
      from: time(2025, 11),
      to: time(2026, 0),
    });
  });

  it('falls back to all time for an unknown value', () => {
    expect(decodeDateRange('nonsense')).toEqual({ preset: 'ALL' });
    expect(decodeDateRange('CUSTOM')).toEqual({ preset: 'ALL' });
  });

  it('orders the picked days and starts again after a finished range', () => {
    const start = addDayToRange({}, new Date(2025, 5, 10, 12));
    expect(start).toEqual({ from: time(2025, 5, 10) });
    const range = addDayToRange(start, new Date(2025, 5, 3));
    expect(range).toEqual({ from: time(2025, 5, 3), to: time(2025, 5, 10) });
    expect(addDayToRange(range, new Date(2025, 5, 5))).toEqual({
      from: time(2025, 5, 5),
    });
  });

  it.each([
    ['no range', {}, [2025, 11], [2026, 0]],
    [
      'a range over more months',
      { from: time(2025, 2, 5), to: time(2025, 7, 9) },
      [2025, 2],
      [2025, 7],
    ],
    [
      'a range within a month',
      { from: time(2025, 2, 5), to: time(2025, 2, 9) },
      [2025, 2],
      [2025, 3],
    ],
    [
      'a range within this month',
      { from: time(2026, 0), to: time(2026, 0) },
      [2025, 11],
      [2026, 0],
    ],
  ])('shows two different months for %s', (_, range, left, right) => {
    expect(getCalendarMonths(range)).toEqual({
      left: new Date(left[0], left[1]),
      right: new Date(right[0], right[1]),
    });
  });
});
