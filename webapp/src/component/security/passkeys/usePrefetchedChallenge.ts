import { useCallback, useEffect, useRef } from 'react';

// The server keeps challenges for 5 minutes, leave a margin for the ceremony itself
const MAX_AGE_MS = 4 * 60 * 1000;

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

  const refetch = useCallback(() => {
    prefetchedRef.current = undefined;
    const request = fetchRef.current();
    requestRef.current = request;
    request.then(
      (value) => {
        if (requestRef.current !== request) return;
        requestRef.current = undefined;
        prefetchedRef.current = { value, fetchedAt: Date.now() };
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
    if (!prefetched || Date.now() - prefetched.fetchedAt >= MAX_AGE_MS) {
      return undefined;
    }
    return prefetched.value;
  }, []);

  const obtain = useCallback((): Promise<T> => {
    const value = fresh();
    if (value) return Promise.resolve(value);
    return requestRef.current ?? refetch();
  }, []);

  const discard = useCallback(() => {
    prefetchedRef.current = undefined;
    requestRef.current = undefined;
  }, []);

  useEffect(() => {
    if (enabled) {
      refetch().catch(() => {});
    }
    return discard;
  }, [enabled]);

  return { fresh, obtain, refetch, discard };
}
