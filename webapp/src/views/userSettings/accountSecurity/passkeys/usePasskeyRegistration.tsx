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
import { PasskeyAssertion } from 'tg.component/security/passkeys/usePasskeyAssertion';

type PasskeyRegistrationOptions =
  components['schemas']['PasskeyRegistrationOptionsModel'];

export type PasskeyRegistrationProof =
  | { password: string; otp?: string }
  | { passkey: PasskeyAssertion };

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
  const expiryTimerRef = useRef<ReturnType<typeof setTimeout>>();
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

  function defaultName() {
    const device = currentPasskeyDevice();
    if (!device) return undefined;
    if (!device.os) return device.browser;
    return t('passkey-default-name', '{browser} on {os}', {
      browser: device.browser,
      os: device.os,
    });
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

  function open() {
    forgetChallenge();
    optionsLoadable.reset();
    setFailure(undefined);
    setStep('confirm');
  }

  function close() {
    forgetChallenge();
    optionsLoadable.reset();
    setFailure(undefined);
    setStep(undefined);
  }

  function backToConfirm(reason: PasskeyFailure | undefined) {
    forgetChallenge();
    optionsLoadable.reset();
    setFailure(reason);
    setStep('confirm');
  }

  function onChallengeExpired() {
    if (creatingRef.current) {
      expiredRef.current = true;
      return;
    }
    backToConfirm(CHALLENGE_EXPIRED);
  }

  async function confirm(proof: PasskeyRegistrationProof) {
    setFailure(undefined);
    const challenge = await optionsLoadable.mutateAsync({
      content: { 'application/json': proof },
    });
    forgetChallenge();
    challengeRef.current = challenge;
    expiryTimerRef.current = setTimeout(
      onChallengeExpired,
      challengeUsableLifetimeMs(challenge.options.timeout)
    );
    setStep('create');
  }

  function clearConfirmError() {
    optionsLoadable.reset();
    setFailure(undefined);
  }

  async function createPasskey() {
    const challenge = challengeRef.current;
    if (creatingRef.current || !challenge) return;
    setFailure(undefined);
    setCreatingState(true);
    const { challengeId, options } = challenge;
    let credential: Awaited<ReturnType<typeof createPasskeyCredential>>;
    try {
      credential = await createPasskeyCredential(options);
    } catch (e) {
      setCreatingState(false);
      if (expiredRef.current) {
        backToConfirm(CHALLENGE_EXPIRED);
      } else {
        setFailure(toPasskeyFailure(e));
      }
      return;
    }
    try {
      await registerLoadable.mutateAsync({
        content: {
          'application/json': { challengeId, credential, name: defaultName() },
        },
      });
    } catch (e) {
      setCreatingState(false);
      backToConfirm(toPasskeyFailure(e));
      return;
    }
    setCreatingState(false);
    close();
    messageService.success(
      <T keyName="passkey-added-success" defaultValue="Passkey added" />
    );
    onRegistered().catch(() => {});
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
    clearConfirmError,
    createPasskey,
  };
}

export type PasskeyRegistration = ReturnType<typeof usePasskeyRegistration>;
