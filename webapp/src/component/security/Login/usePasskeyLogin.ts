import { useEffect, useRef, useState } from 'react';

import { useConfig } from 'tg.globalContext/helpers';
import {
  useGlobalActions,
  useGlobalContext,
} from 'tg.globalContext/GlobalContext';
import { PUBLIC_AUTH_FETCH_OPTIONS } from 'tg.globalContext/useAuthService';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import {
  isConditionalMediationAvailable,
  isWebAuthnSupported,
} from 'tg.component/security/passkeys/webauthn';
import { usePasskeyAssertion } from 'tg.component/security/passkeys/usePasskeyAssertion';

export function usePasskeyLogin() {
  const config = useConfig();
  const { loginWithPasskey } = useGlobalActions();
  const loginRef = useRef(loginWithPasskey);
  loginRef.current = loginWithPasskey;
  const loginLoading = useGlobalContext(
    (c) => c.auth.passkeyLoginLoadable.isLoading
  );
  const available = Boolean(
    config.passkeysEnabled && config.nativeEnabled && isWebAuthnSupported()
  );
  const [conditionalAvailable, setConditionalAvailable] = useState(false);

  const optionsLoadable = useApiMutation({
    url: '/api/public/passkey/authentication-options',
    method: 'post',
    fetchOptions: PUBLIC_AUTH_FETCH_OPTIONS,
  });

  const assertion = usePasskeyAssertion({
    enabled: available,
    fetchOptions: () => optionsLoadable.mutateAsync({}),
    submit: (passkey) => loginRef.current(passkey),
  });

  useEffect(() => {
    if (!available) return;
    let active = true;
    isConditionalMediationAvailable().then((result) => {
      if (!active) return;
      setConditionalAvailable(result);
      if (result) assertion.startConditional();
    });
    return () => {
      active = false;
      assertion.stopConditional();
    };
  }, [available]);

  return {
    available,
    conditionalAvailable,
    pending: assertion.pending || loginLoading,
    failure: assertion.failure,
    start: assertion.start,
    clearFailure: assertion.clearFailure,
  };
}
