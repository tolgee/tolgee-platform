import { RefObject, useState } from 'react';

import { useConfig } from 'tg.globalContext/helpers';
import { isWebAuthnSupported } from 'tg.component/security/passkeys/webauthn';

import { LoginTotpForm } from './LoginTotpForm';
import { LoginPasskeyForm } from './LoginPasskeyForm';

type Credentials = { username: string; password: string };
type Props = {
  methods: string[];
  credentialsRef: RefObject<Credentials>;
  onMfaCancel: () => void;
};

export function LoginSecondFactor({
  methods,
  credentialsRef,
  onMfaCancel,
}: Props) {
  const config = useConfig();
  const passkeyAvailable =
    methods.includes('passkey') &&
    config.passkeysEnabled &&
    isWebAuthnSupported();
  const totpAvailable = methods.includes('totp') || !passkeyAvailable;
  const [codeMode, setCodeMode] = useState(!passkeyAvailable);

  if (passkeyAvailable && !codeMode) {
    return (
      <LoginPasskeyForm
        credentialsRef={credentialsRef}
        totpAvailable={methods.includes('totp')}
        onUseCode={() => setCodeMode(true)}
        onMfaCancel={onMfaCancel}
      />
    );
  }

  return (
    <LoginTotpForm
      credentialsRef={credentialsRef}
      onMfaCancel={onMfaCancel}
      recoveryCodeOnly={!totpAvailable}
      onUsePasskey={passkeyAvailable ? () => setCodeMode(false) : undefined}
    />
  );
}
