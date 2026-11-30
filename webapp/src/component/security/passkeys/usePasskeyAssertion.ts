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
};

type StartOptions = {
  silent?: boolean;
};

export function usePasskeyAssertion({
  fetchOptions,
  submit,
  startAutomatically,
}: Props) {
  const [pending, setPending] = useState(false);
  const [failure, setFailure] = useState<PasskeyFailure>();
  const abortRef = useRef<AbortController>();
  const challenge = usePrefetchedChallenge(fetchOptions);

  useEffect(() => {
    if (startAutomatically) {
      start({ silent: true });
    }
    return abort;
  }, []);

  function start({ silent = false }: StartOptions = {}) {
    const prefetched = challenge.fresh();
    if (prefetched) {
      requestAssertion(prefetched, silent);
      return;
    }
    beginAttempt();
    challenge.obtain().then(
      (fetched) => requestAssertion(fetched, silent),
      (e) => endAttempt(e, silent)
    );
  }

  function abort() {
    abortRef.current?.abort();
    abortRef.current = undefined;
    setPending(false);
  }

  async function requestAssertion(
    passkeyChallenge: PasskeyChallenge,
    silent: boolean
  ) {
    const controller = beginAttempt();
    let submitted = false;
    try {
      const credential = await getPasskeyAssertion(
        passkeyChallenge.options,
        controller.signal
      );
      submitted = true;
      await submit({ challengeId: passkeyChallenge.challengeId, credential });
      challenge.discard();
      endAttempt(undefined, silent, controller);
    } catch (e) {
      if (controller.signal.aborted) return;
      if (submitted) {
        challenge.refetch().catch(() => {});
      }
      endAttempt(e, silent, controller);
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

  function endAttempt(
    error: unknown,
    silent: boolean,
    controller = abortRef.current
  ) {
    if (abortRef.current !== controller) return;
    abortRef.current = undefined;
    setPending(false);
    if (error === undefined) return;
    const result = toPasskeyFailure(error);
    if (silent && result?.kind !== 'api') return;
    setFailure(result);
  }

  return { pending, failure, start, abort };
}
