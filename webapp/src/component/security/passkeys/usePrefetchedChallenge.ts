import { useCallback, useEffect, useRef } from 'react';

// The server keeps challenges for 5 minutes, leave a margin for the ceremony itself
export const CHALLENGE_MAX_AGE_MS = 4 * 60 * 1000;

type Prefetched<T> = { value: T; fetchedAt: number };

/**
 * WebKit can reject `navigator.credentials.create/get` when a network request is awaited between the click and the
 * call, so the challenge has to be fetched before the user clicks.
 */
export function usePrefetchedChallenge<T>(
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
        prefetchedRef.current = { value, fetchedAt: Date.now() };
        refreshTimerRef.current = setTimeout(
          () => refetch().catch(() => {}),
          CHALLENGE_MAX_AGE_MS
        );
      },
      () => {
        if (requestRef.current !== request) return;
        requestRef.current = undefined;
      }
    );
    return request;
  }, []);

  const fresh = useCallback((): T | undefined => {
    const prefetched = prefetchedRef.current;
    if (
      !prefetched ||
      Date.now() - prefetched.fetchedAt >= CHALLENGE_MAX_AGE_MS
    ) {
      return undefined;
    }
    return prefetched.value;
  }, []);

  const remainingMs = useCallback((): number => {
    const prefetched = prefetchedRef.current;
    if (!prefetched) return 0;
    return Math.max(
      0,
      CHALLENGE_MAX_AGE_MS - (Date.now() - prefetched.fetchedAt)
    );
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
