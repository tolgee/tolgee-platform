import {
  addDays,
  addMonths,
  formatISO,
  isValid,
  max,
  min,
  parseISO,
  startOfDay,
  startOfMonth,
  subDays,
  subMonths,
} from 'date-fns';

const PRESETS = [
  'ALL',
  'TODAY',
  'YESTERDAY',
  'LAST_7_DAYS',
  'THIS_MONTH',
  'LAST_MONTH',
  'CUSTOM',
] as const;

export type DateRangePreset = (typeof PRESETS)[number];

type Range = { from?: number; to?: number };

export type DateRangeValue = Range & { preset: DateRangePreset };

export const resolveDateRange = (value: DateRangeValue): Range => {
  const now = Date.now();
  const today = startOfDay(now);
  switch (value.preset) {
    case 'TODAY':
      return { from: today.getTime() };
    case 'YESTERDAY':
      return { from: subDays(today, 1).getTime(), to: today.getTime() };
    case 'LAST_7_DAYS':
      return { from: subDays(today, 6).getTime() };
    case 'THIS_MONTH':
      return { from: startOfMonth(now).getTime() };
    case 'LAST_MONTH':
      return {
        from: startOfMonth(subMonths(now, 1)).getTime(),
        to: startOfMonth(now).getTime(),
      };
    case 'CUSTOM':
      return {
        from: value.from,
        to:
          value.to !== undefined
            ? startOfDay(addDays(value.to, 1)).getTime()
            : undefined,
      };
    case 'ALL':
      return {};
  }
};

export const encodeDateRange = (value: DateRangeValue) => {
  if (value.preset !== 'CUSTOM' || value.from === undefined) {
    return value.preset;
  }
  return [value.from, value.to ?? value.from]
    .map((time) => formatISO(time, { representation: 'date' }))
    .join('_');
};

export const decodeDateRange = (raw: string | undefined): DateRangeValue => {
  const dates = (raw ?? '').split('_').map((date) => parseISO(date));
  if (dates.length === 2 && dates.every(isValid)) {
    const [from, to] = dates.map((date) => startOfDay(date).getTime());
    return { preset: 'CUSTOM', from, to };
  }
  const preset = PRESETS.find((p) => p === raw && p !== 'CUSTOM');
  return { preset: preset ?? 'ALL' };
};

export const addDayToRange = (range: Range, day: Date): Range => {
  const time = startOfDay(day).getTime();
  if (range.from === undefined || range.to !== undefined) {
    return { from: time };
  }
  return { from: Math.min(range.from, time), to: Math.max(range.from, time) };
};

export const getCalendarMonths = ({ from, to }: Range) => {
  const thisMonth = startOfMonth(Date.now());
  if (from === undefined) {
    return { left: subMonths(thisMonth, 1), right: thisMonth };
  }
  const first = startOfMonth(from);
  const last = startOfMonth(to ?? from);
  const right = min([max([last, addMonths(first, 1)]), thisMonth]);
  return { left: min([first, subMonths(right, 1)]), right };
};
