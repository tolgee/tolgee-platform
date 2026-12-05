import { useEffect, useState } from 'react';
import { useRouteMatch } from 'react-router-dom';

import { LINKS } from 'tg.constants/links';
import {
  useGlobalActions,
  useGlobalContext,
} from 'tg.globalContext/GlobalContext';
import { useIsBeingImpersonated, useUser } from 'tg.globalContext/helpers';
import type {
  PasskeyPromptEvent,
  PasskeyPromptTrigger,
} from 'tg.globalContext/useAuthService';
import { isWebAuthnSupported } from 'tg.component/security/passkeys/webauthn';
import { useNoMuiDialogForAWhile } from 'tg.hooks/useNoMuiDialogForAWhile';
import { usePasskeysAvailableForUser } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeysAvailableForUser';

const SIGN_IN_PROMPT_SHOWN_FOR_KEY = 'passkeyPromptShownAfterSignInFor';

export type PasskeyPromptRules = {
  userLoaded: boolean;
  eventOfAnotherUser: boolean;

  passkeysAvailable: boolean;
  eligibleOnServer: boolean;
  hasPasskeys: boolean;
  webAuthnSupported: boolean;
  impersonated: boolean;

  onboardingSurveyActive: boolean;
  quickStartGuideOpen: boolean;
  invitationPending: boolean;
  invitationAccepted: boolean;
  recoveryCodeUsed: boolean;
  passkeysReviewDue: boolean;
  signInPromptShownInSession: boolean;

  screenFreeOfDialogs: boolean;
};

export type PasskeyPromptDecision = 'show' | 'wait' | 'drop';

export const usePasskeyPrompt = () => {
  const user = useUser();
  const { consumePasskeyPromptEvent } = useGlobalActions();
  const event = useGlobalContext((c) => c.auth.passkeyPromptEvent);
  const userFetching = useGlobalContext((c) => c.initialData.isFetching);
  const passkeysAvailable = usePasskeysAvailableForUser();
  const impersonated = useIsBeingImpersonated();
  const onboardingSurveyVersion = useGlobalContext(
    (c) => c.initialData.onboardingSurveyVersion
  );
  const quickStartGuideOpen = useGlobalContext((c) => c.quickStartGuide.open);
  const invitationCode = useGlobalContext((c) => c.auth.invitationCode);
  const acceptingInvitation = useRouteMatch(LINKS.ACCEPT_INVITATION.template);
  const screenFreeOfDialogs = useNoMuiDialogForAWhile({
    enabled: Boolean(event),
  });
  const [shown, setShown] = useState<PasskeyPromptEvent>();

  const trigger = event?.trigger;
  const eligibility = user?.passkeyPrompt;

  const decision =
    trigger &&
    decidePasskeyPrompt(trigger, {
      userLoaded: Boolean(user) && !userFetching,
      eventOfAnotherUser: Boolean(user) && user?.id !== event?.userId,
      passkeysAvailable,
      eligibleOnServer: Boolean(
        trigger === 'SIGN_IN' ? eligibility?.signIn : eligibility?.stepUp
      ),
      hasPasskeys: Boolean(user?.hasPasskeys),
      webAuthnSupported: isWebAuthnSupported(),
      impersonated,
      onboardingSurveyActive: Boolean(onboardingSurveyVersion),
      quickStartGuideOpen: Boolean(quickStartGuideOpen),
      invitationPending: Boolean(invitationCode || acceptingInvitation),
      invitationAccepted: Boolean(event?.invitationAccepted),
      recoveryCodeUsed: Boolean(event?.recoveryCodeUsed),
      passkeysReviewDue: Boolean(user?.passkeysReviewRequired),
      signInPromptShownInSession: wasSignInPromptShownInSession(user?.id),
      screenFreeOfDialogs,
    });

  useEffect(() => {
    if (!event || !decision || decision === 'wait') return;
    if (decision === 'show') {
      if (event.trigger === 'SIGN_IN') rememberSignInPromptShown(event.userId);
      setShown(event);
    }
    consumePasskeyPromptEvent();
  }, [event, decision]);

  useEffect(() => {
    if (shown && shown.userId !== user?.id) setShown(undefined);
  }, [shown, user?.id]);

  return {
    trigger: shown?.trigger,
    close: () => setShown(undefined),
  };
};

export function decidePasskeyPrompt(
  trigger: PasskeyPromptTrigger,
  rules: PasskeyPromptRules
): PasskeyPromptDecision {
  if (rules.eventOfAnotherUser) return 'drop';
  if (!rules.userLoaded) return 'wait';

  const neverShown =
    !rules.passkeysAvailable ||
    !rules.eligibleOnServer ||
    rules.hasPasskeys ||
    !rules.webAuthnSupported ||
    rules.impersonated;
  if (neverShown) return 'drop';

  const staysQuiet =
    rules.onboardingSurveyActive ||
    rules.quickStartGuideOpen ||
    rules.invitationPending ||
    rules.invitationAccepted ||
    rules.recoveryCodeUsed ||
    rules.passkeysReviewDue ||
    (trigger === 'STEP_UP' && rules.signInPromptShownInSession);
  if (staysQuiet) return 'drop';

  if (!rules.screenFreeOfDialogs) return 'wait';

  return 'show';
}

function wasSignInPromptShownInSession(userId: number | undefined) {
  try {
    return sessionStorage.getItem(SIGN_IN_PROMPT_SHOWN_FOR_KEY) === `${userId}`;
  } catch (e) {
    return false;
  }
}

function rememberSignInPromptShown(userId: number | undefined) {
  try {
    sessionStorage.setItem(SIGN_IN_PROMPT_SHOWN_FOR_KEY, `${userId}`);
  } catch (e) {
    return;
  }
}
