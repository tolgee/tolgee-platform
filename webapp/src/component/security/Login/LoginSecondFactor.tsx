import { RefObject, useState } from 'react';

import { useConfig } from 'tg.globalContext/helpers';
import { isWebAuthnSupported } from 'tg.component/security/passkeys/webauthn';
import { Credentials } from 'tg.component/security/Login/Credentials';
import { LoginTotpForm } from 'tg.component/security/Login/LoginTotpForm';
import { LoginPasskeyForm } from 'tg.component/security/Login/LoginPasskeyForm';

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
  const totpEnabled = methods.includes('totp');
  const passkeyUsable =
    methods.includes('passkey') &&
    Boolean(config.passkeysEnabled) &&
    isWebAuthnSupported();
  const [codeMode, setCodeMode] = useState(!passkeyUsable);

  if (passkeyUsable && !codeMode) {
    return (
      <LoginPasskeyForm
        credentialsRef={credentialsRef}
        totpEnabled={totpEnabled}
        onUseCode={() => setCodeMode(true)}
        onMfaCancel={onMfaCancel}
      />
    );
  }

  return (
    <LoginTotpForm
      credentialsRef={credentialsRef}
      onMfaCancel={onMfaCancel}
      totpEnabled={totpEnabled}
      onUsePasskey={passkeyUsable ? () => setCodeMode(false) : undefined}
    />
  );
}
