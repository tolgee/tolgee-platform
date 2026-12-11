import { useApiQuery } from 'tg.service/http/useQueryApi';
import { tokenService } from 'tg.service/TokenService';

const REFRESH_MARGIN_MS = 60_000;
const MIN_REFRESH_INTERVAL_MS = 5_000;
const FALLBACK_REFRESH_INTERVAL_MS = 5 * 60_000;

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

  const token = tokenLoadable.data?.token ?? null;

  return {
    token,
    failed: isAppTokenFailed({
      organizationId,
      hasMintError: Boolean(tokenLoadable.error),
      heldToken: token,
    }),
  };
}

export function isAppTokenFailed(options: {
  organizationId: number | null;
  hasMintError: boolean;
  heldToken: string | null;
}): boolean {
  const { organizationId, hasMintError, heldToken } = options;
  return organizationId === null || (hasMintError && !heldToken);
}

export function getRefreshDelay(token: string | undefined): number | false {
  if (!token) {
    return false;
  }
  let expiration: number | undefined;
  try {
    expiration = tokenService.parseJwt(token).exp;
  } catch (e) {
    return FALLBACK_REFRESH_INTERVAL_MS;
  }
  if (!expiration) {
    return FALLBACK_REFRESH_INTERVAL_MS;
  }
  return Math.max(
    expiration * 1000 - Date.now() - REFRESH_MARGIN_MS,
    MIN_REFRESH_INTERVAL_MS
  );
}
