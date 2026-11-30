import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  clearPasskeysReview,
  getPasskeysReviewDueFor,
  PASSKEYS_REVIEW_STORAGE_KEY,
  passkeysReviewAction,
  reloadPasskeysReview,
  requestPasskeysReview,
} from 'tg.component/security/passkeys/passkeysReview';

const user = (username: string, hasPasskeys: boolean) => ({
  username,
  hasPasskeys,
});

describe('passkeys review flag', () => {
  beforeEach(() => {
    localStorage.clear();
    reloadPasskeysReview();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('survives a page load until it is cleared', () => {
    requestPasskeysReview('Jan@Tolgee.test');
    expect(localStorage.getItem(PASSKEYS_REVIEW_STORAGE_KEY)).toEqual(
      'jan@tolgee.test'
    );

    reloadPasskeysReview();
    expect(getPasskeysReviewDueFor()).toEqual('jan@tolgee.test');

    clearPasskeysReview();
    reloadPasskeysReview();
    expect(getPasskeysReviewDueFor()).toBeUndefined();
    expect(localStorage.getItem(PASSKEYS_REVIEW_STORAGE_KEY)).toBeNull();
  });

  it('keeps working in the tab when the storage is unavailable', () => {
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('denied', 'SecurityError');
    });
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('denied', 'SecurityError');
    });
    vi.spyOn(Storage.prototype, 'removeItem').mockImplementation(() => {
      throw new DOMException('denied', 'SecurityError');
    });

    expect(getPasskeysReviewDueFor()).toBeUndefined();
    requestPasskeysReview('jan@tolgee.test');
    expect(getPasskeysReviewDueFor()).toEqual('jan@tolgee.test');
    clearPasskeysReview();
    expect(getPasskeysReviewDueFor()).toBeUndefined();
  });
});

describe('passkeys review action', () => {
  it('waits while nothing is due or nobody is signed in', () => {
    expect(
      passkeysReviewAction(undefined, user('jan@tolgee.test', true), true)
    ).toEqual('wait');
    expect(passkeysReviewAction('jan@tolgee.test', undefined, true)).toEqual(
      'wait'
    );
  });

  it('shows the review to the user it is due for', () => {
    expect(
      passkeysReviewAction(
        'jan@tolgee.test',
        user('Jan@Tolgee.test', true),
        true
      )
    ).toEqual('show');
  });

  it('clears the flag for a user without passkeys', () => {
    expect(
      passkeysReviewAction(
        'jan@tolgee.test',
        user('jan@tolgee.test', false),
        true
      )
    ).toEqual('clear');
  });

  it('clears the flag for another user', () => {
    expect(
      passkeysReviewAction(
        'jan@tolgee.test',
        user('other@tolgee.test', true),
        true
      )
    ).toEqual('clear');
  });

  it('clears the flag when passkeys are disabled', () => {
    expect(
      passkeysReviewAction(
        'jan@tolgee.test',
        user('jan@tolgee.test', true),
        false
      )
    ).toEqual('clear');
  });
});
