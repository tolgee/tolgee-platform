import { useCallback, useEffect, useRef } from 'react';

export const CHALLENGE_REFRESH_MARGIN_MS = 60 * 1000;

type ChallengeWithTimeout = { options: { timeout: number } };

type Prefetched<T> = { value: T; staleAt: number };

/**
 * WebKit can reject `navigator.credentials.create/get` when a network request is awaited between the click and the
 * call, so the challenge has to be fetched before the user clicks.
 */
export function usePrefetchedChallenge<T extends ChallengeWithTimeout>(
  fetchChallenge: () => Promise<T>,
  enabled = true
) {
  const fetchRef = useRef(fetchChallenge);
  fetchRef.current = fetchChallenge;
  const prefetchedRef = useRef<Prefetched<T>>();
  const requestRef = useRef<Promise<T>>();
  const refreshTimerRef = useRef<ReturnType<typeof setTimeout>>();

  const refetch = useCallback(() => {
    prefetchedRef.current = undefined;
    clearTimeout(refreshTimerRef.current);
    const request = fetchRef.current();
    requestRef.current = request;
    request.then(
      (value) => {
        if (requestRef.current !== request) return;
        requestRef.current = undefined;
        const maxAge = challengeUsableLifetimeMs(value.options.timeout);
        prefetchedRef.current = { value, staleAt: Date.now() + maxAge };
        refreshTimerRef.current = setTimeout(
          () => refetch().catch(() => {}),
          maxAge
        );
      },
      () => {
        if (requestRef.current !== request) return;
        requestRef.current = undefined;
      }
    );
    return request;
  }, []);

  const remainingMs = useCallback((): number => {
    const prefetched = prefetchedRef.current;
    if (!prefetched) return 0;
    return Math.max(0, prefetched.staleAt - Date.now());
  }, []);

  const fresh = useCallback((): T | undefined => {
    if (remainingMs() <= 0) return undefined;
    return prefetchedRef.current?.value;
  }, []);

  const obtain = useCallback((): Promise<T> => {
    const value = fresh();
    if (value) return Promise.resolve(value);
    return requestRef.current ?? refetch();
  }, []);

  const discard = useCallback(() => {
    clearTimeout(refreshTimerRef.current);
    prefetchedRef.current = undefined;
    requestRef.current = undefined;
  }, []);

  useEffect(() => {
    if (enabled) {
      refetch().catch(() => {});
    }
    return discard;
  }, [enabled]);

  return { fresh, obtain, refetch, discard, remainingMs };
}

export function challengeUsableLifetimeMs(timeoutMs: number) {
  return Math.max(timeoutMs - CHALLENGE_REFRESH_MARGIN_MS, timeoutMs / 2);
}
