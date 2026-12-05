import { act } from 'react';
import { createRoot, Root } from 'react-dom/client';

import {
  decidePasskeyPrompt,
  PasskeyPromptRules,
  usePasskeyPrompt,
} from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyPrompt';

const SHOWABLE: PasskeyPromptRules = {
  userLoaded: true,
  eventOfAnotherUser: false,
  passkeysAvailable: true,
  eligibleOnServer: true,
  hasPasskeys: false,
  webAuthnSupported: true,
  impersonated: false,
  onboardingSurveyActive: false,
  quickStartGuideOpen: false,
  invitationPending: false,
  invitationAccepted: false,
  recoveryCodeUsed: false,
  passkeysReviewDue: false,
  signInPromptShownInSession: false,
  screenFreeOfDialogs: true,
};

describe('decidePasskeyPrompt', () => {
  it.each(['SIGN_IN', 'STEP_UP'] as const)(
    'shows after %s when nothing stands in the way',
    (trigger) => {
      expect(decidePasskeyPrompt(trigger, SHOWABLE)).toBe('show');
    }
  );

  it.each<[string, Partial<PasskeyPromptRules>]>([
    ['passkeys are not available for the user', { passkeysAvailable: false }],
    [
      'the server says the account is not eligible',
      { eligibleOnServer: false },
    ],
    ['the user already has a passkey', { hasPasskeys: true }],
    ['the browser does not support WebAuthn', { webAuthnSupported: false }],
    ['the session is impersonated', { impersonated: true }],
    ['the onboarding survey is active', { onboardingSurveyActive: true }],
    ['the quick start guide is open', { quickStartGuideOpen: true }],
    ['an invitation is pending', { invitationPending: true }],
    ['the sign-in accepted an invitation', { invitationAccepted: true }],
    ['the sign-in used a recovery code', { recoveryCodeUsed: true }],
    ['the passkey review is due', { passkeysReviewDue: true }],
    ['the event belongs to another user', { eventOfAnotherUser: true }],
  ])('drops the event when %s', (_, rule) => {
    expect(decidePasskeyPrompt('SIGN_IN', { ...SHOWABLE, ...rule })).toBe(
      'drop'
    );
    expect(decidePasskeyPrompt('STEP_UP', { ...SHOWABLE, ...rule })).toBe(
      'drop'
    );
  });

  it.each<[string, Partial<PasskeyPromptRules>]>([
    ['the user is not loaded yet', { userLoaded: false }],
    ['a dialog is or just was on the screen', { screenFreeOfDialogs: false }],
  ])('waits while %s', (_, rule) => {
    expect(decidePasskeyPrompt('SIGN_IN', { ...SHOWABLE, ...rule })).toBe(
      'wait'
    );
    expect(decidePasskeyPrompt('STEP_UP', { ...SHOWABLE, ...rule })).toBe(
      'wait'
    );
  });

  it('drops a step-up event when the sign-in prompt was shown in this session', () => {
    const rules = { ...SHOWABLE, signInPromptShownInSession: true };
    expect(decidePasskeyPrompt('STEP_UP', rules)).toBe('drop');
    expect(decidePasskeyPrompt('SIGN_IN', rules)).toBe('show');
  });

  it('drops instead of waiting when a hard rule fails while a dialog is open', () => {
    expect(
      decidePasskeyPrompt('STEP_UP', {
        ...SHOWABLE,
        hasPasskeys: true,
        screenFreeOfDialogs: false,
      })
    ).toBe('drop');
  });
});

type Trigger = 'SIGN_IN' | 'STEP_UP';

const state = vi.hoisted(() => ({
  user: undefined as Record<string, unknown> | undefined,
  context: {} as Record<string, any>,
  passkeysAvailable: true,
  impersonated: false,
  webAuthnSupported: true,
  screenFreeOfDialogs: true,
  dialogWatchEnabled: undefined as boolean | undefined,
  acceptingInvitation: false,
  consume: vi.fn(),
}));

vi.mock('tg.globalContext/helpers', () => ({
  useUser: () => state.user,
  useIsBeingImpersonated: () => state.impersonated,
}));

vi.mock('tg.globalContext/GlobalContext', () => ({
  useGlobalActions: () => ({ consumePasskeyPromptEvent: state.consume }),
  useGlobalContext: (selector: (c: unknown) => unknown) =>
    selector(state.context),
}));

vi.mock('react-router-dom', () => ({
  useRouteMatch: () => (state.acceptingInvitation ? {} : null),
}));

vi.mock('tg.component/security/passkeys/webauthn', () => ({
  isWebAuthnSupported: () => state.webAuthnSupported,
}));

vi.mock(
  'tg.views/userSettings/accountSecurity/passkeys/usePasskeysAvailableForUser',
  () => ({ usePasskeysAvailableForUser: () => state.passkeysAvailable })
);

vi.mock('tg.hooks/useNoMuiDialogForAWhile', () => ({
  useNoMuiDialogForAWhile: ({ enabled }: { enabled: boolean }) => {
    state.dialogWatchEnabled = enabled;
    return state.screenFreeOfDialogs;
  },
}));

describe('usePasskeyPrompt', () => {
  let root: Root | undefined;
  let prompt: ReturnType<typeof usePasskeyPrompt>;

  const Harness = () => {
    prompt = usePasskeyPrompt();
    return null;
  };

  const render = () => {
    root = root ?? createRoot(document.createElement('div'));
    act(() => root!.render(<Harness />));
  };

  const fire = (
    trigger: Trigger,
    userId = 1,
    facts: { invitationAccepted?: boolean; recoveryCodeUsed?: boolean } = {}
  ) => {
    state.context.auth.passkeyPromptEvent = { trigger, userId, ...facts };
    render();
  };

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    sessionStorage.clear();
    state.user = {
      id: 1,
      hasPasskeys: false,
      passkeysReviewRequired: false,
      passkeyPrompt: { signIn: true, stepUp: true },
    };
    state.context = {
      auth: {
        passkeyPromptEvent: undefined,
        invitationCode: undefined,
      },
      initialData: { isFetching: false, onboardingSurveyVersion: undefined },
      quickStartGuide: { open: false },
    };
    state.passkeysAvailable = true;
    state.impersonated = false;
    state.webAuthnSupported = true;
    state.screenFreeOfDialogs = true;
    state.acceptingInvitation = false;
    state.consume.mockReset();
    state.consume.mockImplementation(() => {
      state.context.auth.passkeyPromptEvent = undefined;
    });
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
  });

  const expectDropped = () => {
    expect(prompt.trigger).toBeUndefined();
    expect(state.consume).toHaveBeenCalledTimes(1);
  };

  it('stays closed without an event', () => {
    render();
    expect(prompt.trigger).toBeUndefined();
    expect(state.consume).not.toHaveBeenCalled();
  });

  it.each(['SIGN_IN', 'STEP_UP'] as const)(
    'shows after %s and consumes the event',
    (trigger) => {
      fire(trigger);
      expect(prompt.trigger).toBe(trigger);
      expect(state.consume).toHaveBeenCalledTimes(1);
    }
  );

  it('reads the eligibility of the trigger that fired', () => {
    state.user!.passkeyPrompt = { signIn: false, stepUp: true };
    fire('SIGN_IN');
    expectDropped();

    fire('STEP_UP');
    expect(prompt.trigger).toBe('STEP_UP');
  });

  it('stays closed when the server sends no eligibility', () => {
    delete state.user!.passkeyPrompt;
    fire('SIGN_IN');
    expectDropped();
  });

  it('stays closed when passkeys are not available for the user', () => {
    state.passkeysAvailable = false;
    fire('SIGN_IN');
    expectDropped();
  });

  it('stays closed for a user with a passkey', () => {
    state.user!.hasPasskeys = true;
    fire('SIGN_IN');
    expectDropped();
  });

  it('stays closed in a browser without WebAuthn', () => {
    state.webAuthnSupported = false;
    fire('SIGN_IN');
    expectDropped();
  });

  it('stays closed in an impersonated session', () => {
    state.impersonated = true;
    fire('STEP_UP');
    expectDropped();
  });

  it('stays quiet while the onboarding survey is active', () => {
    state.context.initialData.onboardingSurveyVersion = 'default_v1';
    fire('SIGN_IN');
    expectDropped();
  });

  it('stays quiet while the quick start guide is open', () => {
    state.context.quickStartGuide.open = true;
    fire('SIGN_IN');
    expectDropped();
  });

  it('stays quiet while an invitation is waiting in the banner', () => {
    state.context.auth.invitationCode = 'code';
    fire('SIGN_IN');
    expectDropped();
  });

  it('stays quiet on the invitation page', () => {
    state.acceptingInvitation = true;
    fire('SIGN_IN');
    expectDropped();
  });

  it('stays quiet after a sign-in that accepted an invitation', () => {
    fire('SIGN_IN', 1, { invitationAccepted: true });
    expectDropped();
  });

  it('stays quiet after a sign-in with a recovery code', () => {
    fire('SIGN_IN', 1, { recoveryCodeUsed: true });
    expectDropped();
  });

  it('stays quiet while the passkey review is due', () => {
    state.user!.passkeysReviewRequired = true;
    fire('SIGN_IN');
    expectDropped();
  });

  it('drops an event of another user', () => {
    fire('SIGN_IN', 2);
    expectDropped();
  });

  it('waits for the signed-in user to load', () => {
    const user = state.user;
    state.user = undefined;
    fire('SIGN_IN');
    expect(prompt.trigger).toBeUndefined();
    expect(state.consume).not.toHaveBeenCalled();

    state.user = user;
    state.context.initialData.isFetching = true;
    render();
    expect(prompt.trigger).toBeUndefined();

    state.context.initialData.isFetching = false;
    render();
    expect(prompt.trigger).toBe('SIGN_IN');
  });

  it('waits until the screen is free of dialogs', () => {
    state.screenFreeOfDialogs = false;
    fire('STEP_UP');
    expect(prompt.trigger).toBeUndefined();
    expect(state.consume).not.toHaveBeenCalled();

    state.screenFreeOfDialogs = true;
    render();
    expect(prompt.trigger).toBe('STEP_UP');
  });

  it('watches the dialogs only while an event waits', () => {
    render();
    expect(state.dialogWatchEnabled).toBe(false);

    state.screenFreeOfDialogs = false;
    fire('SIGN_IN');
    expect(state.dialogWatchEnabled).toBe(true);
  });

  it('does not show the step-up prompt after the sign-in prompt in the same session', () => {
    fire('SIGN_IN');
    expect(prompt.trigger).toBe('SIGN_IN');
    act(() => prompt.close());
    expect(prompt.trigger).toBeUndefined();

    state.consume.mockClear();
    fire('STEP_UP');
    expectDropped();
  });

  it('shows the sign-in prompt after the step-up prompt in the same session', () => {
    fire('STEP_UP');
    act(() => prompt.close());

    fire('SIGN_IN');
    expect(prompt.trigger).toBe('SIGN_IN');
  });

  it('does not come back on a rerender once closed', () => {
    fire('SIGN_IN');
    act(() => prompt.close());
    render();
    expect(prompt.trigger).toBeUndefined();
  });

  it('closes when the user signs out', () => {
    fire('SIGN_IN');
    state.user = undefined;
    render();
    expect(prompt.trigger).toBeUndefined();
  });
});
