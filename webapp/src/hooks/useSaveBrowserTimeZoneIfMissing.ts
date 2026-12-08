import { useEffect } from 'react';
import { useApiMutation } from 'tg.service/http/useQueryApi';

export const useSaveBrowserTimeZoneIfMissing = (
  jwtToken: string | undefined
) => {
  const { mutate } = useApiMutation({
    url: '/v2/user-preferences/set-time-zone',
    method: 'put',
    fetchOptions: { disableAutoErrorHandle: true },
    invalidatePrefix: '/v2/user-preferences',
  });

  useEffect(() => {
    if (!jwtToken) {
      return;
    }
    mutate({
      content: {
        'application/json': {
          timeZone: Intl.DateTimeFormat().resolvedOptions().timeZone,
          onlyIfEmpty: true,
        },
      },
    });
  }, [jwtToken]);
};
