import { act } from 'react';
import { createRoot, Root } from 'react-dom/client';

import { ConfirmIdentityStep } from 'tg.views/userSettings/accountSecurity/passkeys/ConfirmIdentityStep';
import { PasskeyRegistration } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration';

type FormProps = {
  askOtp: boolean;
  otpHint?: unknown;
  onSubmit: (values: { password: string; otp: string }) => void;
};

const state = vi.hoisted(() => ({
  user: { mfaEnabled: false },
  form: undefined as FormProps | undefined,
}));

vi.mock('@tolgee/react', () => ({
  T: ({ keyName }: { keyName: string }) => keyName,
}));

vi.mock('tg.globalContext/helpers', () => ({
  useUser: () => state.user,
}));

vi.mock('tg.component/security/sensitiveOperation/ConfirmIdentityForm', () => ({
  ConfirmIdentityForm: (props: FormProps) => {
    state.form = props;
    return null;
  },
}));

describe('ConfirmIdentityStep', () => {
  let root: Root | undefined;
  const confirm = vi.fn();

  const render = () => {
    root = createRoot(document.createElement('div'));
    const registration = { confirm } as unknown as PasskeyRegistration;
    act(() =>
      root!.render(<ConfirmIdentityStep registration={registration} />)
    );
  };

  const submit = (values: { password: string; otp: string }) =>
    act(async () => state.form!.onSubmit(values));

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    state.user = { mfaEnabled: false };
    confirm.mockReset();
    confirm.mockResolvedValue(undefined);
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
  });

  it('asks only for the password without 2FA', async () => {
    render();
    expect(state.form!.askOtp).toBe(false);

    await submit({ password: 'secret', otp: '' });
    expect(confirm).toHaveBeenCalledWith({
      password: 'secret',
      otp: undefined,
    });
  });

  it('asks a 2FA user for the code too and says recovery codes do not work', async () => {
    state.user = { mfaEnabled: true };
    render();
    expect(state.form!.askOtp).toBe(true);
    expect(state.form!.otpHint).toBeTruthy();

    await submit({ password: 'secret', otp: '123456' });
    expect(confirm).toHaveBeenCalledWith({ password: 'secret', otp: '123456' });
  });

  it('starts asking for the code when the server says 2FA is on', async () => {
    confirm.mockRejectedValueOnce({ code: 'mfa_enabled' });
    render();

    await submit({ password: 'secret', otp: '' });
    expect(state.form!.askOtp).toBe(true);

    await submit({ password: 'secret', otp: '123456' });
    expect(confirm).toHaveBeenLastCalledWith({
      password: 'secret',
      otp: '123456',
    });
  });

  it('keeps the code field away after another error', async () => {
    confirm.mockRejectedValueOnce({ code: 'bad_credentials' });
    render();

    await submit({ password: 'wrong', otp: '' });
    expect(state.form!.askOtp).toBe(false);
  });
});
