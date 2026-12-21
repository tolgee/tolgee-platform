import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  dateLocale,
  formatMoney,
  moneyFractionDigits,
  useDateFormatter,
} from './useLocale';

vi.mock('@tginternal/library/hooks/useCurrentLanguage', () => ({
  useCurrentLanguage: () => 'en',
}));

describe('money currency', () => {
  it('formats in the currency it is given', () => {
    expect(formatMoney('en', 'EUR', 12)).toContain('€');
    expect(formatMoney('en', 'USD', 12)).toContain('$');
  });

  it('lets a caller override the surrounding currency', () => {
    // An invoice keeps the currency it was issued in, even inside a USD organization.
    expect(formatMoney('en', 'USD', 12, { currency: 'EUR' })).toContain('€');
  });
});

describe('money fraction digits', () => {
  it('defaults to two digits either side', () => {
    expect(moneyFractionDigits()).toEqual({
      maximumFractionDigits: 2,
      minimumFractionDigits: 2,
    });
  });

  it('pulls the minimum down with the maximum, so Intl does not throw', () => {
    expect(moneyFractionDigits({ maximumFractionDigits: 0 })).toEqual({
      maximumFractionDigits: 0,
      minimumFractionDigits: 0,
    });

    expect(() =>
      new Intl.NumberFormat('en', {
        style: 'currency',
        currency: 'EUR',
        ...moneyFractionDigits({ maximumFractionDigits: 0 }),
      }).format(12.5)
    ).not.toThrow();
  });

  it('leaves an explicit minimum alone when it fits', () => {
    expect(
      moneyFractionDigits({
        minimumFractionDigits: 0,
        maximumFractionDigits: 2,
      })
    ).toEqual({ maximumFractionDigits: 2, minimumFractionDigits: 0 });
  });
});

describe('dateLocale', () => {
  const withBrowser = (languages: string[]) => {
    vi.spyOn(navigator, 'languages', 'get').mockReturnValue(languages);
    vi.spyOn(navigator, 'language', 'get').mockReturnValue(languages[0] ?? '');
  };

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it.each([
    ['en', ['en-GB'], 'en-GB'],
    ['en', ['de-DE', 'en-GB'], 'en-GB'],
    ['en', ['de-DE'], 'en'],
    ['en', ['en-US'], 'en-US'],
    ['en', ['en'], 'en'],
    ['en', [], 'en'],
    ['zh', ['zh-TW'], 'zh'],
    ['zh', ['zh-TW', 'zh-CN'], 'zh-CN'],
    ['zh', ['zh-SG'], 'zh-SG'],
    ['pt', ['pt-PT'], 'pt-PT'],
    ['en', ['not_a_tag', 'en-GB'], 'en-GB'],
    [undefined, ['en-GB'], undefined],
  ])('UI %s, browser %j gives %s', (ui, browser, expected) => {
    withBrowser(browser);
    expect(dateLocale(ui)).toEqual(expected);
  });

  it('formats day first and 24-hour time for an English UI in a en-GB browser', () => {
    withBrowser(['en-GB']);
    const formatDate = useDateFormatter();
    expect(formatDate(new Date(2026, 0, 31))).toEqual('31/01/2026');
    expect(
      formatDate(new Date(2026, 0, 31, 15, 5), {
        hour: 'numeric',
        minute: 'numeric',
      })
    ).toEqual('15:05');
  });
});
