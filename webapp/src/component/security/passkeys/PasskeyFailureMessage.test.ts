import { describe, expect, it } from 'vitest';
import {
  passkeyFailureSeverity,
  toPasskeyFailure,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';

const domError = (name: string) => new DOMException('message', name);

describe('passkey failure', () => {
  it.each([
    ['NotAllowedError', true, undefined],
    ['NotAllowedError', false, { kind: 'click-again' }],
    ['AbortError', true, undefined],
    ['AbortError', false, undefined],
    ['InvalidStateError', true, { kind: 'already-on-device' }],
    ['InvalidStateError', false, { kind: 'already-on-device' }],
    ['SecurityError', true, { kind: 'browser' }],
    ['NotSupportedError', false, { kind: 'browser' }],
  ])('%s with inUserGesture=%s', (name, inUserGesture, expected) => {
    expect(toPasskeyFailure(domError(name), { inUserGesture })).toEqual(
      expected
    );
  });

  it('treats a missing gesture flag as a user gesture', () => {
    expect(toPasskeyFailure(domError('NotAllowedError'))).toBeUndefined();
  });

  it('is a browser failure for a TypeError', () => {
    expect(toPasskeyFailure(new TypeError('bad options'))).toEqual({
      kind: 'browser',
    });
  });

  it('carries the API error code', () => {
    expect(toPasskeyFailure({ code: 'invalid_passkey' })).toEqual({
      kind: 'api',
      code: 'invalid_passkey',
    });
  });

  it('hides a cancelled step-up', () => {
    expect(
      toPasskeyFailure({ code: 'authentication_cancelled' })
    ).toBeUndefined();
  });

  it('falls back to an unexpected error without a code', () => {
    expect(toPasskeyFailure(new Error('boom'))).toEqual({
      kind: 'api',
      code: 'unexpected_error_occurred',
    });
    expect(toPasskeyFailure(undefined)).toEqual({
      kind: 'api',
      code: 'unexpected_error_occurred',
    });
  });

  it('carries the new passkey error codes', () => {
    expect(toPasskeyFailure({ code: 'passkey_not_found' })).toEqual({
      kind: 'api',
      code: 'passkey_not_found',
    });
    expect(toPasskeyFailure({ code: 'too_many_passkeys' })).toEqual({
      kind: 'api',
      code: 'too_many_passkeys',
    });
  });

  it('shows click-again as info and the rest as errors', () => {
    expect(passkeyFailureSeverity({ kind: 'click-again' })).toEqual('info');
    expect(passkeyFailureSeverity({ kind: 'browser' })).toEqual('error');
    expect(passkeyFailureSeverity({ kind: 'already-on-device' })).toEqual(
      'error'
    );
    expect(passkeyFailureSeverity({ kind: 'api', code: 'x' })).toEqual('error');
  });
});
