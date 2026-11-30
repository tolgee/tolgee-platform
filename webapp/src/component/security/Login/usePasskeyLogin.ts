import { useEffect, useRef, useState } from 'react';

import { useConfig } from 'tg.globalContext/helpers';
import {
  useGlobalActions,
  useGlobalContext,
} from 'tg.globalContext/GlobalContext';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import {
  getPasskeyAssertion,
  isConditionalMediationAvailable,
  isWebAuthnSupported,
} from 'tg.component/security/passkeys/webauthn';
import {
  PasskeyAssertion,
  PasskeyChallenge,
  usePasskeyAssertion,
} from 'tg.component/security/passkeys/usePasskeyAssertion';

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
  const conditionalRef = useRef<AbortController>();
  const conditionalAvailableRef = useRef(false);
  const conditionalTimerRef = useRef<ReturnType<typeof setTimeout>>();

  const optionsLoadable = useApiMutation({
    url: '/api/public/passkey/authentication-options',
    method: 'post',
    fetchOptions: {
      disableAuthRedirect: true,
      disableErrorNotification: true,
      disable404Redirect: true,
      disableAutoErrorHandle: true,
    },
  });

  const assertion = usePasskeyAssertion({
    enabled: available,
    fetchOptions: () => optionsLoadable.mutateAsync({}),
    submit: (passkey) => loginRef.current(passkey),
    onBeforeRequest: stopConditional,
    onSettled: (succeeded) => {
      if (!succeeded) startConditional();
    },
  });

  const [conditionalAvailable, setConditionalAvailable] = useState(false);

  useEffect(() => {
    if (!available) return;
    let active = true;
    isConditionalMediationAvailable().then((result) => {
      if (!active) return;
      conditionalAvailableRef.current = result;
      setConditionalAvailable(result);
      if (result) startConditional();
    });
    return () => {
      active = false;
      conditionalAvailableRef.current = false;
      stopConditional();
    };
  }, [available]);

  function stopConditional() {
    clearTimeout(conditionalTimerRef.current);
    conditionalRef.current?.abort();
    conditionalRef.current = undefined;
  }

  async function startConditional() {
    stopConditional();
    if (!conditionalAvailableRef.current) return;
    const controller = new AbortController();
    conditionalRef.current = controller;

    let passkeyChallenge: PasskeyChallenge;
    try {
      passkeyChallenge = await assertion.challenge.obtain();
    } catch (e) {
      return;
    }
    if (conditionalRef.current !== controller) return;

    conditionalTimerRef.current = setTimeout(
      startConditional,
      assertion.challenge.remainingMs() + 1000
    );

    let credential: PasskeyAssertion['credential'];
    try {
      credential = await getPasskeyAssertion(
        passkeyChallenge.options,
        controller.signal,
        'conditional'
      );
    } catch (e) {
      if (conditionalRef.current === controller) stopConditional();
      return;
    }
    if (conditionalRef.current !== controller) return;
    stopConditional();
    assertion.challenge.discard();
    assertion.clearFailure();

    try {
      await loginRef.current({
        challengeId: passkeyChallenge.challengeId,
        credential,
      });
    } catch (e) {
      assertion.reportFailure(e);
      assertion.challenge.refetch().catch(() => {});
      startConditional();
    }
  }

  return {
    available,
    conditionalAvailable,
    pending: assertion.pending || loginLoading,
    failure: assertion.failure,
    start: assertion.start,
  };
}
