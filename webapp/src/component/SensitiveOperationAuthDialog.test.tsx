import { act } from 'react';
import { createRoot, Root } from 'react-dom/client';

import { SensitiveOperationAuthDialog } from 'tg.component/SensitiveOperationAuthDialog';

type PaneProps = {
  submit: (passkey: unknown) => Promise<unknown>;
  onCancel: () => void;
};
type FormProps = {
  onSubmit: (values: { password: string; otp: string }) => void;
  onCancel: () => void;
};
type MutateOptions = { onSuccess: (response: unknown) => void };

const state = vi.hoisted(() => ({
  user: { hasPasskeys: true, mfaEnabled: false },
  pane: undefined as PaneProps | undefined,
  form: undefined as FormProps | undefined,
  respond: undefined as ((response: unknown) => void) | undefined,
}));

const superTokenRequestSuccess = vi.fn();
const superTokenRequestCancel = vi.fn();

vi.mock('@tolgee/react', () => ({
  T: ({ keyName }: { keyName: string }) => keyName,
}));

vi.mock('tg.globalContext/helpers', () => ({
  useUser: () => state.user,
  useConfig: () => ({ passkeysEnabled: true }),
}));

vi.mock('tg.globalContext/GlobalContext', () => ({
  useGlobalActions: () => ({
    superTokenRequestSuccess,
    superTokenRequestCancel,
  }),
  useGlobalContext: () => true,
}));

vi.mock('tg.globalContext/useAuthService', () => ({
  isRecoveryCode: (otp: string) => !!otp && !/^\d{6}$/.test(otp),
}));

vi.mock('tg.component/GlobalLoading', () => ({
  useLoadingRegister: () => {},
}));

vi.mock('tg.component/security/passkeys/webauthn', () => ({
  isWebAuthnSupported: () => true,
}));

vi.mock(
  'tg.component/security/sensitiveOperation/useSuperTokenMutation',
  () => ({
    useSuperTokenMutation: () => ({
      isLoading: false,
      reset: () => {},
      mutateAsync: () =>
        new Promise((resolve) => {
          state.respond = resolve;
        }),
      mutate: (_: unknown, { onSuccess }: MutateOptions) => {
        state.respond = onSuccess;
      },
    }),
  })
);

vi.mock(
  'tg.component/security/sensitiveOperation/ConfirmIdentityPasskeyPane',
  () => ({
    ConfirmIdentityPasskeyPane: (props: PaneProps) => {
      state.pane = props;
      return null;
    },
  })
);

vi.mock('tg.component/security/sensitiveOperation/ConfirmIdentityForm', () => ({
  ConfirmIdentityForm: (props: FormProps) => {
    state.form = props;
    return null;
  },
}));

const RESPONSE = { accessToken: 'super-token' };

describe('SensitiveOperationAuthDialog', () => {
  let root: Root | undefined;

  const render = () => {
    root = createRoot(document.createElement('div'));
    act(() => root!.render(<SensitiveOperationAuthDialog />));
  };

  const respond = () => act(async () => state.respond!(RESPONSE));

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    state.user = { hasPasskeys: true, mfaEnabled: false };
    state.pane = undefined;
    state.form = undefined;
    vi.clearAllMocks();
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
  });

  describe('with a passkey', () => {
    it('completes the waiting requests', async () => {
      render();
      state.pane!.submit({});
      await respond();

      expect(superTokenRequestSuccess).toHaveBeenCalledWith('super-token');
    });

    it('ignores a response that arrives after the user cancelled', async () => {
      render();
      state.pane!.submit({});
      act(() => state.pane!.onCancel());
      await respond();

      expect(superTokenRequestCancel).toHaveBeenCalledTimes(1);
      expect(superTokenRequestSuccess).not.toHaveBeenCalled();
    });
  });

  describe('with the password or a code', () => {
    beforeEach(() => {
      state.user = { hasPasskeys: false, mfaEnabled: true };
    });

    it('ignores a response that arrives after the user cancelled', async () => {
      render();
      state.form!.onSubmit({ password: '', otp: '123456' });
      act(() => state.form!.onCancel());
      await respond();

      expect(superTokenRequestSuccess).not.toHaveBeenCalled();
    });

    it.each([
      ['123456', false],
      ['recovery-code', true],
    ])(
      'tells whether the code %s is a recovery code',
      async (otp, expected) => {
        render();
        state.form!.onSubmit({ password: '', otp });
        await respond();

        expect(superTokenRequestSuccess).toHaveBeenCalledWith('super-token', {
          confirmedWithoutPasskey: true,
          recoveryCodeUsed: expected,
        });
      }
    );
  });
});
