import { useDateFormatter } from 'tg.hooks/useLocale';

export const useShortDateTimeFormatter = () => {
  const formatDate = useDateFormatter();
  return (value: number) =>
    formatDate(value, { dateStyle: 'short', timeStyle: 'short' });
};
