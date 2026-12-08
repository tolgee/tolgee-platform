import { useEffect, useRef, useState } from 'react';
import { T, useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { messageService } from 'tg.service/MessageService';
import {
  createPasskeyCredential,
  isWebAuthnSupported,
} from 'tg.component/security/passkeys/webauthn';
import {
  PasskeyFailure,
  toPasskeyFailure,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';
import { challengeUsableLifetimeMs } from 'tg.component/security/passkeys/usePrefetchedChallenge';
import { currentPasskeyDevice } from 'tg.component/security/passkeys/passkeyDevice';

type PasskeyRegistrationOptions =
  components['schemas']['PasskeyRegistrationOptionsModel'];

export type PasskeyRegistrationProof =
  components['schemas']['PasskeyRegistrationOptionsRequestDto'];

export type PasskeyRegistrationStep = 'confirm' | 'create';

const CHALLENGE_EXPIRED: PasskeyFailure = {
  kind: 'api',
  code: 'passkey_challenge_expired',
};

export function usePasskeyRegistration({
  onRegistered,
}: {
  onRegistered: () => Promise<unknown>;
}) {
  const { t } = useTranslate();
  const [step, setStep] = useState<PasskeyRegistrationStep>();
  const [creating, setCreating] = useState(false);
  const [failure, setFailure] = useState<PasskeyFailure>();
  const challengeRef = useRef<PasskeyRegistrationOptions>();
  const creatingRef = useRef(false);
  const expiredRef = useRef(false);
  const attemptRef = useRef(0);
  const expiryTimerRef = useRef<ReturnType<typeof setTimeout>>();
  const browserPromptRef = useRef<AbortController>();
  const supported = isWebAuthnSupported();

  const optionsLoadable = useApiMutation({
    url: '/v2/user/passkeys/registration-options',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  const registerLoadable = useApiMutation({
    url: '/v2/user/passkeys',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  useEffect(() => () => clearTimeout(expiryTimerRef.current), []);

  function open() {
    resetTo('confirm');
  }

  function close() {
    browserPromptRef.current?.abort();
    setCreatingState(false);
    resetTo(undefined);
  }

  async function confirm(proof: PasskeyRegistrationProof) {
    const attempt = attemptRef.current;
    setFailure(undefined);
    const challenge = await optionsLoadable.mutateAsync({
      content: { 'application/json': proof },
    });
    if (attempt !== attemptRef.current) return;
    forgetChallenge();
    challengeRef.current = challenge;
    expiryTimerRef.current = setTimeout(
      onChallengeExpired,
      challengeUsableLifetimeMs(challenge.options.timeout)
    );
    setStep('create');
  }

  async function createPasskey() {
    const challenge = challengeRef.current;
    if (creatingRef.current || !challenge) return;
    setFailure(undefined);
    setCreatingState(true);
    const { challengeId, options } = challenge;
    const attempt = attemptRef.current;
    const browserPrompt = new AbortController();
    browserPromptRef.current = browserPrompt;
    let credential: Awaited<ReturnType<typeof createPasskeyCredential>>;
    try {
      credential = await createPasskeyCredential(options, browserPrompt.signal);
    } catch (e) {
      if (attempt !== attemptRef.current) return;
      setCreatingState(false);
      if (expiredRef.current) {
        backToConfirm(CHALLENGE_EXPIRED);
      } else {
        setFailure(toPasskeyFailure(e));
      }
      return;
    }
    if (attempt !== attemptRef.current) return;
    try {
      await registerLoadable.mutateAsync({
        content: {
          'application/json': { challengeId, credential, name: defaultName() },
        },
      });
    } catch (e) {
      if (attempt !== attemptRef.current) return;
      setCreatingState(false);
      backToConfirm(toPasskeyFailure(e));
      return;
    }
    messageService.success(
      <T keyName="passkey-added-success" defaultValue="Passkey added" />
    );
    onRegistered().catch(() => {});
    if (attempt !== attemptRef.current) return;
    close();
  }

  function onChallengeExpired() {
    if (creatingRef.current) {
      expiredRef.current = true;
      return;
    }
    backToConfirm(CHALLENGE_EXPIRED);
  }

  function backToConfirm(reason: PasskeyFailure | undefined) {
    resetTo('confirm', reason);
  }

  function resetTo(
    nextStep: PasskeyRegistrationStep | undefined,
    reason?: PasskeyFailure
  ) {
    attemptRef.current += 1;
    forgetChallenge();
    optionsLoadable.reset();
    setFailure(reason);
    setStep(nextStep);
  }

  function forgetChallenge() {
    clearTimeout(expiryTimerRef.current);
    challengeRef.current = undefined;
    expiredRef.current = false;
  }

  function setCreatingState(value: boolean) {
    creatingRef.current = value;
    setCreating(value);
  }

  function defaultName() {
    const device = currentPasskeyDevice();
    if (!device) return undefined;
    if (!device.os) return device.browser;
    return t('passkey-default-name', '{browser} on {os}', {
      browser: device.browser,
      os: device.os,
      noWrap: true,
    });
  }

  return {
    supported,
    step,
    creating,
    failure,
    confirmLoadable: optionsLoadable,
    open,
    close,
    confirm,
    createPasskey,
  };
}

export type PasskeyRegistration = ReturnType<typeof usePasskeyRegistration>;
