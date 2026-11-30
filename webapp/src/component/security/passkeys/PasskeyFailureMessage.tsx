import { T } from '@tolgee/react';

import { TranslatedError } from 'tg.translationTools/TranslatedError';
import {
  isPasskeyAlreadyOnDeviceError,
  isPasskeyCancelledError,
  isPasskeyNotAllowedError,
} from 'tg.component/security/passkeys/webauthn';

export type PasskeyFailure =
  | { kind: 'click-again' }
  | { kind: 'register-click-again' }
  | { kind: 'browser' }
  | { kind: 'already-on-device' }
  | { kind: 'api'; code: string };

export function toPasskeyFailure(
  e: unknown,
  { inUserGesture = true }: { inUserGesture?: boolean } = {}
): PasskeyFailure | undefined {
  if (!inUserGesture && isPasskeyNotAllowedError(e)) {
    return { kind: 'click-again' };
  }
  if (isPasskeyCancelledError(e)) {
    return undefined;
  }
  if (isPasskeyAlreadyOnDeviceError(e)) {
    return { kind: 'already-on-device' };
  }
  if (e instanceof DOMException || e instanceof TypeError) {
    return { kind: 'browser' };
  }
  const code = (e as { code?: string } | undefined)?.code;
  if (code === 'authentication_cancelled') {
    return undefined;
  }
  return { kind: 'api', code: code || 'unexpected_error_occurred' };
}

export function passkeyFailureSeverity(failure: PasskeyFailure) {
  if (
    failure.kind === 'click-again' ||
    failure.kind === 'register-click-again'
  ) {
    return 'info';
  }
  return 'error';
}

export const PasskeyFailureMessage = ({
  failure,
}: {
  failure: PasskeyFailure;
}) => {
  switch (failure.kind) {
    case 'click-again':
      return (
        <T
          keyName="passkey-click-again"
          defaultValue="Your passkey is ready. Click the button again to continue."
        />
      );
    case 'register-click-again':
      return (
        <T
          keyName="passkey-register-click-again"
          defaultValue="Confirmed. Click Add passkey again to create your passkey."
        />
      );
    case 'already-on-device':
      return (
        <T
          keyName="passkey-already-on-device"
          defaultValue="This device already has a passkey for your account."
        />
      );
    case 'browser':
      return (
        <T
          keyName="passkey-browser-error"
          defaultValue="Your browser could not use the passkey. Try again or use another method."
        />
      );
    case 'api':
      return <TranslatedError code={failure.code} />;
  }
};
