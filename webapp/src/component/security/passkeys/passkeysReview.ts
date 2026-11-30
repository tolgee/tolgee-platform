import { useSyncExternalStore } from 'react';

export const PASSKEYS_REVIEW_STORAGE_KEY = 'passkeysReviewDueFor';

const listeners = new Set<() => void>();
let dueFor: string | undefined;
let loaded = false;

function load() {
  if (loaded) return;
  loaded = true;
  try {
    dueFor = localStorage.getItem(PASSKEYS_REVIEW_STORAGE_KEY) ?? undefined;
  } catch (e) {
    dueFor = undefined;
  }
}

function update(value: string | undefined) {
  loaded = true;
  dueFor = value;
  try {
    if (value === undefined) {
      localStorage.removeItem(PASSKEYS_REVIEW_STORAGE_KEY);
    } else {
      localStorage.setItem(PASSKEYS_REVIEW_STORAGE_KEY, value);
    }
  } catch (e) {
    // the review still shows in this tab when the storage is unavailable
  }
  listeners.forEach((listener) => listener());
}

export function requestPasskeysReview(username: string) {
  update(username.toLowerCase());
}

export function clearPasskeysReview() {
  update(undefined);
}

export function getPasskeysReviewDueFor() {
  load();
  return dueFor;
}

/** Forgets the in-memory state, so the next read comes from the storage again. */
export function reloadPasskeysReview() {
  loaded = false;
  dueFor = undefined;
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function usePasskeysReviewDueFor() {
  return useSyncExternalStore(subscribe, getPasskeysReviewDueFor);
}

type ReviewUser = { username: string; hasPasskeys: boolean };

export function passkeysReviewAction(
  reviewDueFor: string | undefined,
  user: ReviewUser | undefined,
  passkeysEnabled: boolean
): 'wait' | 'show' | 'clear' {
  if (!reviewDueFor || !user) return 'wait';
  if (
    !passkeysEnabled ||
    !user.hasPasskeys ||
    user.username.toLowerCase() !== reviewDueFor
  ) {
    return 'clear';
  }
  return 'show';
}
