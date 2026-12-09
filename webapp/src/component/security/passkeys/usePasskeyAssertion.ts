import { useEffect, useRef, useState } from 'react';

import {
  getPasskeyAssertion,
  PasskeyAssertionCredential,
  RequestOptionsJson,
  signalUnknownPasskey,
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
};

type AttemptKind = {
  silent: boolean;
  inUserGesture: boolean;
  conditional?: boolean;
};

type Attempt = AttemptKind & { controller: AbortController };

const CONDITIONAL_REARM_DELAY_MS = 1000;
export const CONDITIONAL_RETRY_DELAY_MS = 5000;
const CONDITIONAL_RETRY_MAX_DELAY_MS = 5 * 60_000;

export const conditionalRetryDelayMs = (failures: number) =>
  Math.min(
    CONDITIONAL_RETRY_DELAY_MS * 2 ** failures,
    CONDITIONAL_RETRY_MAX_DELAY_MS
  );

export function usePasskeyAssertion({
  fetchOptions,
  submit,
  startAutomatically,
  enabled = true,
}: Props) {
  const [pending, setPending] = useState(false);
  const [failure, setFailure] = useState<PasskeyFailure>();
  const submitRef = useRef(submit);
  submitRef.current = submit;
  const attemptRef = useRef<Attempt>();
  const conditionalWantedRef = useRef(false);
  const conditionalTimerRef = useRef<ReturnType<typeof setTimeout>>();
  const conditionalFailuresRef = useRef(0);
  const challenge = usePrefetchedChallenge(fetchOptions, enabled);

  useEffect(() => {
    if (startAutomatically && enabled) {
      startAutomatic();
    }
    return () => {
      stopConditional();
      abort();
    };
  }, []);

  function start() {
    if (!enabled) return;
    const prefetched = challenge.fresh();
    const attempt = beginAttempt({ silent: false, inUserGesture: true });
    if (prefetched) {
      requestAssertion(prefetched, attempt);
      return;
    }
    challenge.obtain().then(
      () => {
        if (finishIfCurrent(attempt)) {
          setFailure({ kind: 'click-again' });
          armConditional();
        }
      },
      (e) => {
        if (failIfCurrent(e, attempt)) {
          armConditional();
        }
      }
    );
  }

  function startAutomatic() {
    const attempt = beginAttempt({ silent: true, inUserGesture: false });
    challenge.obtain().then(
      (fetched) => {
        if (isCurrent(attempt)) {
          requestAssertion(fetched, attempt);
        }
      },
      (e) => failIfCurrent(e, attempt)
    );
  }

  function startConditional() {
    conditionalWantedRef.current = true;
    armConditional();
  }

  function stopConditional() {
    conditionalWantedRef.current = false;
    clearTimeout(conditionalTimerRef.current);
    if (attemptRef.current?.conditional) {
      abort();
    }
  }

  function abort() {
    attemptRef.current?.controller.abort();
    attemptRef.current = undefined;
    setPending(false);
  }

  function armConditional() {
    if (!conditionalWantedRef.current) return;
    if (attemptRef.current && !attemptRef.current.conditional) return;
    const attempt = beginAttempt({
      silent: true,
      inUserGesture: false,
      conditional: true,
    });
    challenge.obtain().then(
      (fetched) => {
        if (!isCurrent(attempt)) return;
        conditionalFailuresRef.current = 0;
        conditionalTimerRef.current = setTimeout(
          armConditional,
          challenge.remainingMs() + CONDITIONAL_REARM_DELAY_MS
        );
        requestAssertion(fetched, attempt);
      },
      () => {
        if (!finishIfCurrent(attempt)) return;
        conditionalTimerRef.current = setTimeout(
          armConditional,
          conditionalRetryDelayMs(conditionalFailuresRef.current++)
        );
      }
    );
  }

  async function requestAssertion(
    passkeyChallenge: PasskeyChallenge,
    attempt: Attempt
  ) {
    let credential: PasskeyAssertionCredential | undefined;
    try {
      credential = await getPasskeyAssertion(
        passkeyChallenge.options,
        attempt.controller.signal,
        attempt.conditional ? 'conditional' : undefined
      );
      if (!isCurrent(attempt)) return;
      if (attempt.conditional) {
        clearTimeout(conditionalTimerRef.current);
        setPending(true);
        setFailure(undefined);
      }
      challenge.discard();
      await submitRef.current({
        challengeId: passkeyChallenge.challengeId,
        credential,
      });
      finishIfCurrent(attempt);
    } catch (e) {
      if (attempt.controller.signal.aborted) return;
      if (credential) {
        challenge.refetch().catch(() => {});
        if (
          (e as { code?: string } | undefined)?.code === 'passkey_not_found'
        ) {
          signalUnknownPasskey(passkeyChallenge.options.rpId, credential.id);
        }
      }
      const conditionalRequestRejected = attempt.conditional && !credential;
      if (failIfCurrent(e, attempt) && !conditionalRequestRejected) {
        armConditional();
      }
    }
  }

  function beginAttempt(kind: AttemptKind): Attempt {
    clearTimeout(conditionalTimerRef.current);
    attemptRef.current?.controller.abort();
    const attempt = { ...kind, controller: new AbortController() };
    attemptRef.current = attempt;
    if (!kind.conditional) {
      setPending(true);
      setFailure(undefined);
    }
    return attempt;
  }

  function isCurrent(attempt: Attempt) {
    return attemptRef.current === attempt;
  }

  function finishIfCurrent(attempt: Attempt) {
    if (!isCurrent(attempt)) return false;
    attemptRef.current = undefined;
    setPending(false);
    return true;
  }

  function failIfCurrent(error: unknown, attempt: Attempt) {
    if (!finishIfCurrent(attempt)) return false;
    const result = toPasskeyFailure(error, {
      inUserGesture: attempt.inUserGesture,
    });
    if (!attempt.silent || result?.kind === 'api') {
      setFailure(result);
    }
    return true;
  }

  function clearFailure() {
    setFailure(undefined);
  }

  return {
    pending,
    failure,
    start,
    startConditional,
    stopConditional,
    abort,
    clearFailure,
  };
}
