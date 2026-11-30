import { useEffect, useRef, useState } from 'react';

import {
  getPasskeyAssertion,
  PasskeyAssertionCredential,
  RequestOptionsJson,
} from 'tg.component/security/passkeys/webauthn';
import {
  PasskeyFailure,
  toPasskeyFailure,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';
import { usePrefetchedChallenge } from 'tg.component/security/passkeys/usePrefetchedChallenge';

export type PasskeyChallenge = {
  challengeId: string;
  options: RequestOptionsJson;
};

export type PasskeyAssertion = {
  challengeId: string;
  credential: PasskeyAssertionCredential;
};

type Props = {
  fetchOptions: () => Promise<PasskeyChallenge>;
  submit: (assertion: PasskeyAssertion) => Promise<unknown>;
  startAutomatically?: boolean;
  enabled?: boolean;
  onBeforeRequest?: () => void;
  onSettled?: (succeeded: boolean) => void;
};

type Attempt = { silent: boolean; direct: boolean };

export function usePasskeyAssertion({
  fetchOptions,
  submit,
  startAutomatically,
  enabled = true,
  onBeforeRequest,
  onSettled,
}: Props) {
  const [pending, setPending] = useState(false);
  const [failure, setFailure] = useState<PasskeyFailure>();
  const abortRef = useRef<AbortController>();
  const challenge = usePrefetchedChallenge(fetchOptions, enabled);

  useEffect(() => {
    if (startAutomatically && enabled) {
      startAutomatic();
    }
    return abort;
  }, []);

  function start() {
    if (!enabled) return;
    const prefetched = challenge.fresh();
    if (prefetched) {
      requestAssertion(prefetched, { silent: false, direct: true });
      return;
    }
    const controller = beginAttempt();
    challenge.obtain().then(
      () => {
        if (abortRef.current !== controller) return;
        finishAttempt(controller);
        setFailure({ kind: 'click-again' });
      },
      (e) => failAttempt(e, { silent: false, direct: true }, controller)
    );
  }

  function startAutomatic() {
    const controller = beginAttempt();
    challenge.obtain().then(
      (fetched) => {
        if (abortRef.current !== controller) return;
        requestAssertion(fetched, { silent: true, direct: false });
      },
      (e) => failAttempt(e, { silent: true, direct: false }, controller)
    );
  }

  function abort() {
    abortRef.current?.abort();
    abortRef.current = undefined;
    setPending(false);
  }

  async function requestAssertion(
    passkeyChallenge: PasskeyChallenge,
    attempt: Attempt
  ) {
    onBeforeRequest?.();
    const controller = beginAttempt();
    let submitted = false;
    try {
      const credential = await getPasskeyAssertion(
        passkeyChallenge.options,
        controller.signal
      );
      submitted = true;
      challenge.discard();
      await submit({ challengeId: passkeyChallenge.challengeId, credential });
      if (finishAttempt(controller)) {
        onSettled?.(true);
      }
    } catch (e) {
      if (controller.signal.aborted) return;
      if (submitted) {
        challenge.refetch().catch(() => {});
      }
      if (failAttempt(e, attempt, controller)) {
        onSettled?.(false);
      }
    }
  }

  function beginAttempt() {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    setPending(true);
    setFailure(undefined);
    return controller;
  }

  function finishAttempt(controller: AbortController) {
    if (abortRef.current !== controller) return false;
    abortRef.current = undefined;
    setPending(false);
    return true;
  }

  function failAttempt(
    error: unknown,
    { silent, direct }: Attempt,
    controller: AbortController
  ) {
    if (!finishAttempt(controller)) return false;
    const result = toPasskeyFailure(error, direct);
    if (!silent || result?.kind === 'api') {
      setFailure(result);
    }
    return true;
  }

  function reportFailure(error: unknown) {
    setFailure(toPasskeyFailure(error));
  }

  function clearFailure() {
    setFailure(undefined);
  }

  return {
    pending,
    failure,
    start,
    abort,
    reportFailure,
    clearFailure,
    challenge,
  };
}
