import { useTranslate } from '@tolgee/react';
import { StyledColumnHeader } from 'tg.views/userSettings/notifications/notificationsTableStyles';

export const ChannelColumnHeaders = () => {
  const { t } = useTranslate();
  return (
    <>
      <StyledColumnHeader alignSelf="center">
        {t('settings_notifications_channel_in_app')}
      </StyledColumnHeader>
      <StyledColumnHeader alignSelf="center">
        {t('settings_notifications_channel_email')}
      </StyledColumnHeader>
    </>
  );
};
