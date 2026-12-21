import { T, useTranslate } from '@tolgee/react';

import { useApiMutation } from 'tg.service/http/useQueryApi';
import { messageService } from 'tg.service/MessageService';
import { confirmation } from 'tg.hooks/confirmation';
import { NOTIFICATION_SETTINGS_PREFIX } from 'tg.views/userSettings/notifications/useNotificationSettings';

export const useResetNotificationSettings = () => {
  const { t } = useTranslate();
  const resetMutation = useApiMutation({
    url: '/v2/notification-settings',
    method: 'delete',
    invalidatePrefix: NOTIFICATION_SETTINGS_PREFIX,
  });

  return () =>
    confirmation({
      title: t(
        'settings_notifications_reset_title',
        'Reset notification settings?'
      ),
      message: t(
        'settings_notifications_reset_message',
        'All notification settings, including custom project settings, will be reset to defaults.'
      ),
      confirmButtonText: t('settings_notifications_reset_confirm', 'Reset'),
      onConfirm: async () => {
        await resetMutation.mutateAsync({});
        messageService.success(
          <T keyName="settings_notifications_message_saved" />
        );
      },
    });
};
