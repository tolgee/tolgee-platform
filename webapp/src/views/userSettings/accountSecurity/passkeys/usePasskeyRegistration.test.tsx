import { act } from 'react';
import { createRoot, Root } from 'react-dom/client';
import {
  afterEach,
  beforeAll,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest';

const mocks = vi.hoisted(() => ({
  requestOptions: vi.fn(),
  resetOptions: vi.fn(),
  register: vi.fn(),
  createPasskeyCredential: vi.fn(),
  signalUnknownPasskey: vi.fn(),
  success: vi.fn(),
}));

vi.mock('tg.service/http/useQueryApi', () => ({
  useApiMutation: ({ url }: { url: string }) =>
    url === '/v2/user/passkeys/registration-options'
      ? { mutateAsync: mocks.requestOptions, reset: mocks.resetOptions }
      : { mutateAsync: mocks.register },
}));

vi.mock('tg.component/security/passkeys/webauthn', async (original) => ({
  ...(await original<object>()),
  isWebAuthnSupported: () => true,
  createPasskeyCredential: mocks.createPasskeyCredential,
  signalUnknownPasskey: mocks.signalUnknownPasskey,
}));

vi.mock('tg.component/security/passkeys/passkeyDevice', () => ({
  currentPasskeyDevice: () => ({ browser: 'Chrome', os: 'macOS' }),
}));

vi.mock('tg.service/MessageService', () => ({
  messageService: { success: mocks.success },
}));

vi.mock('@tolgee/react', () => ({
  T: () => null,
  useTranslate: () => ({
    t: (_key: string, defaultValue: string, options?: { noWrap?: boolean }) =>
      options?.noWrap ? defaultValue : `${defaultValue}\u200c`,
  }),
}));

import { usePasskeyRegistration } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration';

const TIMEOUT_MS = 5 * 60 * 1000;
const CHALLENGE = {
  challengeId: 'challenge-1',
  options: { rp: { id: 'tolgee.test' }, timeout: TIMEOUT_MS },
};
const CREDENTIAL = { id: 'credential-1' };
const PROOF = { password: 'admin' };

const onRegistered = vi.fn();
let root: Root | undefined;
let registration: ReturnType<typeof usePasskeyRegistration>;

function Probe() {
  registration = usePasskeyRegistration({ onRegistered });
  return null;
}

function render() {
  root = createRoot(document.createElement('div'));
  act(() => root!.render(<Probe />));
}

async function openAndConfirm() {
  act(() => registration.open());
  await act(async () => {
    await registration.confirm(PROOF);
  });
}

describe('usePasskeyRegistration', () => {
  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    vi.useFakeTimers();
    mocks.requestOptions.mockResolvedValue(CHALLENGE);
    mocks.createPasskeyCredential.mockResolvedValue(CREDENTIAL);
    mocks.register.mockResolvedValue({});
    onRegistered.mockResolvedValue(undefined);
    render();
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
    vi.clearAllMocks();
    vi.useRealTimers();
  });

  it('opens on the confirm step without asking the server for a challenge', () => {
    expect(registration.step).toBeUndefined();
    act(() => registration.open());

    expect(registration.step).toEqual('confirm');
    expect(mocks.requestOptions).not.toHaveBeenCalled();
  });

  it('sends the proof and moves to the create step', async () => {
    await openAndConfirm();

    expect(mocks.requestOptions).toHaveBeenCalledWith({
      content: { 'application/json': PROOF },
    });
    expect(registration.step).toEqual('create');
    expect(mocks.createPasskeyCredential).not.toHaveBeenCalled();
  });

  it('stays on the confirm step when the proof is refused', async () => {
    mocks.requestOptions.mockRejectedValue({ code: 'bad_credentials' });
    act(() => registration.open());
    await act(async () => {
      await expect(registration.confirm(PROOF)).rejects.toEqual({
        code: 'bad_credentials',
      });
    });

    expect(registration.step).toEqual('confirm');
    expect(mocks.createPasskeyCredential).not.toHaveBeenCalled();
  });

  it('creates the passkey, stores it and closes', async () => {
    await openAndConfirm();
    await act(async () => {
      await registration.createPasskey();
    });

    expect(mocks.createPasskeyCredential).toHaveBeenCalledWith(
      CHALLENGE.options,
      expect.any(AbortSignal)
    );
    expect(mocks.register).toHaveBeenCalledWith({
      content: {
        'application/json': {
          challengeId: 'challenge-1',
          credential: CREDENTIAL,
          name: '{browser} on {os}',
        },
      },
    });
    expect(registration.step).toBeUndefined();
    expect(mocks.success).toHaveBeenCalledTimes(1);
    expect(onRegistered).toHaveBeenCalledTimes(1);
  });

  it('keeps the create step open when the browser prompt is cancelled', async () => {
    mocks.createPasskeyCredential.mockRejectedValueOnce(
      new DOMException('cancelled', 'NotAllowedError')
    );
    await openAndConfirm();
    await act(async () => {
      await registration.createPasskey();
    });

    expect(registration.step).toEqual('create');
    expect(registration.failure).toBeUndefined();
    expect(registration.creating).toEqual(false);
    expect(mocks.register).not.toHaveBeenCalled();

    await act(async () => {
      await registration.createPasskey();
    });
    expect(mocks.requestOptions).toHaveBeenCalledTimes(1);
    expect(registration.step).toBeUndefined();
  });

  it('shows a passkey that already is on the device on the create step', async () => {
    mocks.createPasskeyCredential.mockRejectedValue(
      new DOMException('exists', 'InvalidStateError')
    );
    await openAndConfirm();
    await act(async () => {
      await registration.createPasskey();
    });

    expect(registration.step).toEqual('create');
    expect(registration.failure).toEqual({ kind: 'already-on-device' });
  });

  it.each([
    'passkey_challenge_expired',
    'too_many_passkeys',
    'invalid_passkey',
  ])(
    'goes back to the confirm step on %s without making the browser forget the passkey',
    async (code) => {
      mocks.register.mockRejectedValue({ code });
      await openAndConfirm();
      await act(async () => {
        await registration.createPasskey();
      });

      expect(registration.step).toEqual('confirm');
      expect(registration.failure).toEqual({ kind: 'api', code });
      expect(mocks.signalUnknownPasskey).not.toHaveBeenCalled();
      expect(onRegistered).not.toHaveBeenCalled();
    }
  );

  it('goes back to the confirm step when the challenge expires', async () => {
    await openAndConfirm();
    act(() => {
      vi.advanceTimersByTime(TIMEOUT_MS);
    });

    expect(registration.step).toEqual('confirm');
    expect(registration.failure).toEqual({
      kind: 'api',
      code: 'passkey_challenge_expired',
    });
    await act(async () => {
      await registration.createPasskey();
    });
    expect(mocks.createPasskeyCredential).not.toHaveBeenCalled();
  });

  it('does not interrupt an open browser prompt when the challenge expires', async () => {
    let rejectPrompt: (e: unknown) => void = () => {};
    mocks.createPasskeyCredential.mockReturnValue(
      new Promise((_, reject) => {
        rejectPrompt = reject;
      })
    );
    await openAndConfirm();
    let creation: Promise<void>;
    act(() => {
      creation = registration.createPasskey();
    });
    act(() => {
      vi.advanceTimersByTime(TIMEOUT_MS);
    });
    expect(registration.step).toEqual('create');

    await act(async () => {
      rejectPrompt(new DOMException('cancelled', 'NotAllowedError'));
      await creation;
    });
    expect(registration.step).toEqual('confirm');
    expect(registration.failure).toEqual({
      kind: 'api',
      code: 'passkey_challenge_expired',
    });
  });

  it('ignores a confirmation that answers after the dialog was closed', async () => {
    let resolveOptions: (challenge: typeof CHALLENGE) => void = () => {};
    mocks.requestOptions.mockReturnValue(
      new Promise((resolve) => {
        resolveOptions = resolve;
      })
    );
    act(() => registration.open());
    let confirmation: Promise<void>;
    act(() => {
      confirmation = registration.confirm(PROOF);
    });
    act(() => registration.close());
    await act(async () => {
      resolveOptions(CHALLENGE);
      await confirmation;
    });

    expect(registration.step).toBeUndefined();
    await act(async () => {
      await registration.createPasskey();
    });
    expect(mocks.createPasskeyCredential).not.toHaveBeenCalled();
    act(() => {
      vi.advanceTimersByTime(TIMEOUT_MS);
    });
    expect(registration.step).toBeUndefined();
    expect(registration.failure).toBeUndefined();
  });

  it('ignores a confirmation that answers after the dialog was reopened', async () => {
    let resolveOptions: (challenge: typeof CHALLENGE) => void = () => {};
    mocks.requestOptions.mockReturnValue(
      new Promise((resolve) => {
        resolveOptions = resolve;
      })
    );
    act(() => registration.open());
    let confirmation: Promise<void>;
    act(() => {
      confirmation = registration.confirm(PROOF);
    });
    act(() => registration.close());
    act(() => registration.open());
    await act(async () => {
      resolveOptions(CHALLENGE);
      await confirmation;
    });

    expect(registration.step).toEqual('confirm');
  });

  it('forgets the challenge when the dialog is closed', async () => {
    await openAndConfirm();
    act(() => registration.close());
    act(() => {
      vi.advanceTimersByTime(TIMEOUT_MS);
    });

    expect(registration.step).toBeUndefined();
    expect(registration.failure).toBeUndefined();
  });

  it('closes while the browser prompt never answers, and ignores a late passkey', async () => {
    let resolvePrompt: (credential: unknown) => void = () => {};
    mocks.createPasskeyCredential.mockReturnValue(
      new Promise((resolve) => {
        resolvePrompt = resolve;
      })
    );
    await openAndConfirm();
    let creation: Promise<void>;
    act(() => {
      creation = registration.createPasskey();
    });
    expect(registration.creating).toEqual(true);

    act(() => registration.close());
    expect(registration.step).toBeUndefined();
    expect(registration.creating).toEqual(false);
    const signal = mocks.createPasskeyCredential.mock
      .calls[0][1] as AbortSignal;
    expect(signal.aborted).toEqual(true);

    await act(async () => {
      resolvePrompt(CREDENTIAL);
      await creation;
    });
    expect(mocks.register).not.toHaveBeenCalled();
    expect(registration.step).toBeUndefined();
  });

  it('shows no failure when the closed browser prompt rejects', async () => {
    let rejectPrompt: (error: unknown) => void = () => {};
    mocks.createPasskeyCredential.mockReturnValue(
      new Promise((_, reject) => {
        rejectPrompt = reject;
      })
    );
    await openAndConfirm();
    let creation: Promise<void>;
    act(() => {
      creation = registration.createPasskey();
    });
    act(() => registration.close());

    await act(async () => {
      rejectPrompt(new DOMException('aborted', 'AbortError'));
      await creation;
    });
    expect(registration.failure).toBeUndefined();
    expect(registration.step).toBeUndefined();
  });

  describe('closed while the passkey is being stored', () => {
    let finishStoring: { resolve: () => void; reject: (e: unknown) => void };
    let creation: Promise<void>;

    beforeEach(async () => {
      mocks.register.mockReturnValue(
        new Promise<void>((resolve, reject) => {
          finishStoring = { resolve, reject };
        })
      );
      await openAndConfirm();
      await act(async () => {
        creation = registration.createPasskey();
      });
      expect(mocks.register).toHaveBeenCalledTimes(1);
      act(() => registration.close());
    });

    it('stays closed when storing fails', async () => {
      await act(async () => {
        finishStoring.reject({ code: 'passkey_challenge_expired' });
        await creation;
      });
      expect(registration.step).toBeUndefined();
      expect(registration.failure).toBeUndefined();
    });

    it('still lists the stored passkey and leaves a reopened dialog open', async () => {
      await act(async () => registration.open());
      await act(async () => {
        finishStoring.resolve();
        await creation;
      });
      expect(onRegistered).toHaveBeenCalledTimes(1);
      expect(mocks.success).toHaveBeenCalledTimes(1);
      expect(registration.step).toEqual('confirm');
    });
  });
});
