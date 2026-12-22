import { useEffect } from 'react';
import { useHistory, useLocation } from 'react-router-dom';
import { useReportEvent } from 'tg.hooks/useReportEvent';

// The top bar can mount twice while a page loads, before the parameters are removed.
let lastReportedSearch: string | undefined;

/** Notification emails mark their links with `notificationSource=email`; see CommentEmailSender.emailSourceParams. */
export const NotificationEmailOpenReporter = () => {
  const reportEvent = useReportEvent();
  const location = useLocation();
  const history = useHistory();

  useEffect(() => {
    const params = new URLSearchParams(location.search);
    if (
      params.get('notificationSource') !== 'email' ||
      lastReportedSearch === location.search
    ) {
      return;
    }
    lastReportedSearch = location.search;
    reportEvent('NOTIFICATION_OPENED', {
      channel: 'email',
      notificationType: params.get('notificationType') ?? undefined,
    });
    params.delete('notificationSource');
    params.delete('notificationType');
    history.replace({ ...location, search: params.toString() });
  }, [location.search]);

  return null;
};
