import { useTranslate } from '@tolgee/react';
import { useUser } from 'tg.globalContext/helpers';
import { useListFormatter } from 'tg.hooks/useLocale';

type Member = { id: number; name?: string; username: string };

export const useActivityPeople = (
  members: Member[],
  selectedUsers: string[],
  {
    nobody,
    isLoading,
    hasUnknown,
  }: { nobody: boolean; isLoading: boolean; hasUnknown: boolean }
) => {
  const { t } = useTranslate();
  const user = useUser();
  const formatList = useListFormatter();

  const options = members.map((m) => ({
    value: String(m.id),
    label:
      m.id === user?.id
        ? t('activity_filter_me', { name: m.name })
        : m.name || m.username,
  }));
  const selectedNames = options
    .filter((o) => selectedUsers.includes(o.value))
    .map((o) => o.label);

  const getSummary = () => {
    if (nobody) return t('activity_stream_no_users');
    if (isLoading) return '';
    return formatList([
      ...selectedNames,
      ...(hasUnknown ? [t('activity_group_unknown_author')] : []),
    ]);
  };

  return { options, summary: getSummary() };
};
