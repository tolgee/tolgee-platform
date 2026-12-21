import { useApiQuery } from 'tg.service/http/useQueryApi';

export const NOTIFICATION_SETTINGS_PREFIX = '/v2/notification-settings';

export const useNotificationSettings = () =>
  useApiQuery({
    url: '/v2/notification-settings',
    method: 'get',
    options: { keepPreviousData: true },
  });
