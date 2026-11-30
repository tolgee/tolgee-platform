import { useState } from 'react';
import { T, useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { useUser } from 'tg.globalContext/helpers';
import { useGlobalActions } from 'tg.globalContext/GlobalContext';
import { messageService } from 'tg.service/MessageService';
import { tokenService } from 'tg.service/TokenService';
import {
  createPasskeyCredential,
  isWebAuthnSupported,
  signalUnknownPasskey,
} from 'tg.component/security/passkeys/webauthn';
import {
  PasskeyFailure,
  toPasskeyFailure,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';
import { usePrefetchedChallenge } from 'tg.component/security/passkeys/usePrefetchedChallenge';
import { currentPasskeyDevice } from 'tg.component/security/passkeys/passkeyDevice';

type PasskeyRegistrationOptions =
  components['schemas']['PasskeyRegistrationOptionsModel'];

const SUPER_TOKEN_MIN_REMAINING_MS = 60 * 1000;

export function usePasskeyRegistration({
  onRegistered,
}: {
  onRegistered: () => Promise<unknown>;
}) {
  const user = useUser();
  const { waitForSuperToken } = useGlobalActions();
  const { t } = useTranslate();
  const [adding, setAdding] = useState(false);
  const [failure, setFailure] = useState<PasskeyFailure>();
  const supported = isWebAuthnSupported();

  const optionsLoadable = useApiMutation({
    url: '/v2/user/passkeys/registration-options',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  const registrationChallenge = usePrefetchedChallenge(
    () => optionsLoadable.mutateAsync({}),
    supported
  );

  const registerLoadable = useApiMutation({
    url: '/v2/user/passkeys',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  function defaultName() {
    const device = currentPasskeyDevice();
    if (!device) return undefined;
    if (!device.os) return device.browser;
    return t('passkey-default-name', '{browser} on {os}', {
      browser: device.browser,
      os: device.os,
    });
  }

  function addPasskey() {
    if (adding) return;
    setFailure(undefined);
    if (needsStepUp()) {
      stepUpFirst();
      return;
    }
    const prefetched = registrationChallenge.fresh();
    if (prefetched) {
      register(prefetched);
      return;
    }
    setAdding(true);
    registrationChallenge.obtain().then(
      () => {
        setAdding(false);
        setFailure({ kind: 'register-click-again' });
      },
      (e) => {
        setAdding(false);
        setFailure(toPasskeyFailure(e));
      }
    );
  }

  function needsStepUp() {
    return (
      user?.needsSuperJwtToken &&
      tokenService.superPowersRemainingMs(tokenService.getToken()) <
        SUPER_TOKEN_MIN_REMAINING_MS
    );
  }

  function stepUpFirst() {
    setAdding(true);
    waitForSuperToken({
      onSuccess: () => {
        setAdding(false);
        setFailure({ kind: 'register-click-again' });
      },
      onCancel: () => setAdding(false),
    });
  }

  async function register({
    challengeId,
    options,
  }: PasskeyRegistrationOptions) {
    setAdding(true);
    let credential: Awaited<ReturnType<typeof createPasskeyCredential>>;
    try {
      credential = await createPasskeyCredential(options);
    } catch (e) {
      setAdding(false);
      setFailure(toPasskeyFailure(e));
      return;
    }
    registrationChallenge.discard();
    try {
      await registerLoadable.mutateAsync({
        content: {
          'application/json': { challengeId, credential, name: defaultName() },
        },
      });
      await onRegistered();
      messageService.success(
        <T keyName="passkey-added-success" defaultValue="Passkey added" />
      );
    } catch (e) {
      const code = (e as { code?: string } | undefined)?.code;
      if (code && code !== 'passkey_already_registered') {
        signalUnknownPasskey(options.rp.id, credential.id);
      }
      setFailure(toPasskeyFailure(e));
    } finally {
      registrationChallenge.refetch().catch(() => {});
      setAdding(false);
    }
  }

  return { adding, failure, supported, addPasskey };
}
