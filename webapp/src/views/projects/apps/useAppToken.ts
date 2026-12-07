import { useApiQuery } from 'tg.service/http/useQueryApi';
import { tokenService } from 'tg.service/TokenService';

const REFRESH_MARGIN_MS = 60_000;
const MIN_REFRESH_INTERVAL_MS = 5_000;

export type AppTokenResult = {
  token: string | null;
  failed: boolean;
};

export function useAppToken(
  organizationId: number | null,
  installId: number
): AppTokenResult {
  const tokenLoadable = useApiQuery({
    url: '/v2/organizations/{organizationId}/apps/{installId}/token',
    method: 'post',
    path: { organizationId: organizationId ?? 0, installId },
    options: {
      enabled: organizationId !== null,
      // The token authorizes API calls as the user it was minted for. Dropping it as soon
      // as nothing renders it keeps it from being handed to whoever signs in next in this tab.
      cacheTime: 0,
      refetchInterval: (data) => getRefreshDelay(data?.token),
      refetchIntervalInBackground: true,
    },
  });

  return {
    token: tokenLoadable.data?.token ?? null,
    failed: organizationId === null || Boolean(tokenLoadable.error),
  };
}

/** Token lifetime comes from the server's `tolgee.apps.token-expiration`. */
export function getRefreshDelay(token: string | undefined): number | false {
  if (!token) {
    return false;
  }
  let expiration: number | undefined;
  try {
    expiration = tokenService.parseJwt(token).exp;
  } catch (e) {
    return false;
  }
  if (!expiration) {
    return false;
  }
  return Math.max(
    expiration * 1000 - Date.now() - REFRESH_MARGIN_MS,
    MIN_REFRESH_INTERVAL_MS
  );
}
