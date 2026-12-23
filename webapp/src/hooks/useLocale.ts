import { createContext, useContext } from 'react';
import { useCurrentLanguage } from '@tginternal/library/hooks/useCurrentLanguage';

/**
 * The currency the surrounding screen is denominated in. Money is formatted with it unless a
 * caller passes its own — an invoice, for instance, keeps the currency it was issued in even
 * after the organization moves to another one.
 */
export const MoneyCurrencyContext = createContext<string>('EUR');

export const MoneyCurrencyProvider = MoneyCurrencyContext.Provider;

export const moneyFractionDigits = (options?: Intl.NumberFormatOptions) => {
  const maximumFractionDigits = options?.maximumFractionDigits ?? 2;
  return {
    maximumFractionDigits,
    minimumFractionDigits: Math.min(
      options?.minimumFractionDigits ?? 2,
      maximumFractionDigits
    ),
  };
};

export const formatMoney = (
  language: string | undefined,
  currency: string,
  number: number | undefined,
  options?: Intl.NumberFormatOptions
) => {
  const { maximumFractionDigits, minimumFractionDigits } =
    moneyFractionDigits(options);
  const rounded = Number(number?.toFixed(maximumFractionDigits)) || 0;

  return new Intl.NumberFormat(language, {
    style: 'currency',
    currency,
    ...options,
    maximumFractionDigits,
    minimumFractionDigits,
  }).format(rounded);
};

export const useMoneyFormatter = () => {
  const language = useCurrentLanguage();
  const contextCurrency = useContext(MoneyCurrencyContext);
  return (number: number | undefined, options?: Intl.NumberFormatOptions) =>
    formatMoney(language, contextCurrency, number, options);
};

export const dateLocale = (uiLanguage: string | undefined) => {
  if (!uiLanguage) {
    return undefined;
  }
  const ui = new Intl.Locale(uiLanguage);
  const uiScript = ui.maximize().script;
  const tags = [...(navigator.languages ?? []), navigator.language].filter(
    Boolean
  );
  for (const tag of tags) {
    try {
      const locale = new Intl.Locale(tag);
      if (
        locale.language === ui.language &&
        locale.maximize().script === uiScript
      ) {
        return tag;
      }
    } catch {
      continue;
    }
  }
  return uiLanguage;
};

export const useDateFormatter = () => {
  const locale = dateLocale(useCurrentLanguage());
  return (
    date: number | Date | undefined,
    options?: Intl.DateTimeFormatOptions
  ) => new Intl.DateTimeFormat(locale, options).format(date);
};

export const useDateRangeFormatter = () => {
  const locale = dateLocale(useCurrentLanguage());
  return (from: number | Date, to: number | Date) =>
    new Intl.DateTimeFormat(locale).formatRange(from, to);
};

export const useNumberFormatter = () => {
  const language = useCurrentLanguage();
  return (number: number, options?: Intl.NumberFormatOptions) =>
    new Intl.NumberFormat(language, options).format(number);
};

export const useListFormatter = () => {
  const language = useCurrentLanguage();
  return (items: string[]) =>
    new Intl.ListFormat(language, {
      type: 'conjunction',
      style: 'narrow',
    }).format(items);
};
