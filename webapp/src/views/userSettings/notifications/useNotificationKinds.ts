import { useTranslate } from '@tolgee/react';
import { components } from 'tg.service/apiSchema.generated';
import { useEnabledFeatures } from 'tg.globalContext/helpers';
import { Channel } from 'tg.views/userSettings/notifications/ChannelRow';

export type Settings = components['schemas']['NotificationSettingModel'];
type Group = components['schemas']['NotificationSettingsRequest']['group'];
type GroupChannels = components['schemas']['NotificationSettingGroupModel'];

export type NotificationKind = {
  group: Group;
  settingsKey: Exclude<keyof Settings, 'summaryFrequency' | 'customized'>;
  label: string;
  description: string;
  emailedInSummary: boolean;
  inBell: boolean;
};

export const channelValue = (channels: GroupChannels, channel: Channel) =>
  channel === 'IN_APP' ? channels.inApp : channels.email;

export const useNotificationKinds = (): NotificationKind[] => {
  const { t } = useTranslate();
  const { isEnabled } = useEnabledFeatures();

  const kinds: NotificationKind[] = [
    {
      group: 'NEW_KEYS',
      settingsKey: 'newKeys',
      label: t('settings_notifications_new_keys', 'New keys'),
      description: t(
        'settings_notifications_new_keys_description',
        'Keys waiting for translation in your languages'
      ),
      emailedInSummary: true,
      inBell: true,
    },
    {
      group: 'TRANSLATIONS_TO_CHECK',
      settingsKey: 'translationsToCheck',
      label: t('settings_notifications_strings_to_check', 'Strings to check'),
      description: t(
        'settings_notifications_translations_to_check_description',
        'Outdated, not reviewed, with QA issues or a low AI score'
      ),
      emailedInSummary: true,
      inBell: true,
    },
    {
      group: 'SUGGESTIONS',
      settingsKey: 'suggestions',
      label: t(
        'settings_notifications_suggestions_to_decide',
        'Suggestions to decide'
      ),
      description: t(
        'settings_notifications_suggestions_to_decide_description',
        'Suggestions waiting for your decision'
      ),
      emailedInSummary: true,
      inBell: true,
    },
    {
      group: 'MENTIONS',
      settingsKey: 'mentions',
      label: t('settings_notifications_mentions', 'Mentions'),
      description: t(
        'settings_notifications_mentions_and_replies_description',
        'Mentions and replies in your threads'
      ),
      emailedInSummary: false,
      inBell: true,
    },
    {
      group: 'COMMENTS',
      settingsKey: 'comments',
      label: t('settings_notifications_comments', 'Comments'),
      description: t(
        'settings_notifications_all_comments_description',
        'All new comments in your languages'
      ),
      emailedInSummary: true,
      inBell: false,
    },
  ];

  if (isEnabled('TASKS')) {
    kinds.unshift({
      group: 'TASKS',
      settingsKey: 'tasks',
      label: t('settings_notifications_tasks_description'),
      description: t('settings_notifications_tasks_subdescription'),
      emailedInSummary: false,
      inBell: true,
    });
  }

  return kinds;
};
