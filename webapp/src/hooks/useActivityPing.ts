import { useEffect } from 'react';
import { useThrottledCallback } from 'use-debounce';
import { useApiMutation } from 'tg.service/http/useQueryApi';

const ACTIVITY_EVENTS = ['click', 'keydown', 'mousemove', 'focus'];

export const useActivityPing = (enabled: boolean) => {
  const pingMutation = useApiMutation({
    url: '/v2/notifications/activity-ping',
    method: 'post',
    fetchOptions: { disableAutoErrorHandle: true },
  });

  const ping = useThrottledCallback(() => pingMutation.mutate({}), 60_000, {
    trailing: false,
  });

  useEffect(() => {
    if (!enabled) {
      return;
    }
    const onActivity = () => {
      if (document.visibilityState === 'visible') {
        ping();
      }
    };
    ACTIVITY_EVENTS.forEach((e) => window.addEventListener(e, onActivity));
    return () =>
      ACTIVITY_EVENTS.forEach((e) => window.removeEventListener(e, onActivity));
  }, [enabled, ping]);
};
