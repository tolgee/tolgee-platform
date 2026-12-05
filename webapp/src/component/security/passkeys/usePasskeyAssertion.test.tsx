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

const webauthn = vi.hoisted(() => ({
  getPasskeyAssertion: vi.fn(),
  signalUnknownPasskey: vi.fn(),
}));

vi.mock('tg.component/security/passkeys/webauthn', async (original) => ({
  ...(await original<object>()),
  ...webauthn,
}));

import { usePasskeyAssertion } from 'tg.component/security/passkeys/usePasskeyAssertion';

const CHALLENGE = {
  challengeId: 'challenge-1',
  options: { rpId: 'tolgee.test', timeout: 5 * 60 * 1000 },
};
const CREDENTIAL = { id: 'credential-1' };

const submit = vi.fn();
let root: Root | undefined;
let assertion: ReturnType<typeof usePasskeyAssertion>;

function Probe() {
  assertion = usePasskeyAssertion({
    fetchOptions: () => Promise.resolve(CHALLENGE as any),
    submit,
  });
  return null;
}

async function renderWithPrefetchedChallenge() {
  root = createRoot(document.createElement('div'));
  await act(async () => root!.render(<Probe />));
}

async function start() {
  await act(async () => assertion.start());
}

describe('usePasskeyAssertion', () => {
  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    webauthn.getPasskeyAssertion.mockResolvedValue(CREDENTIAL);
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
    vi.clearAllMocks();
  });

  it('submits the assertion with its challenge', async () => {
    submit.mockResolvedValue(undefined);
    await renderWithPrefetchedChallenge();
    await start();

    expect(submit).toHaveBeenCalledWith({
      challengeId: 'challenge-1',
      credential: CREDENTIAL,
    });
    expect(assertion.failure).toBeUndefined();
    expect(webauthn.signalUnknownPasskey).not.toHaveBeenCalled();
  });

  it('tells the browser to forget a passkey the server does not know', async () => {
    submit.mockRejectedValue({ code: 'passkey_not_found' });
    await renderWithPrefetchedChallenge();
    await start();

    expect(webauthn.signalUnknownPasskey).toHaveBeenCalledWith(
      'tolgee.test',
      'credential-1'
    );
    expect(assertion.failure).toEqual({
      kind: 'api',
      code: 'passkey_not_found',
    });
  });

  it.each([
    'invalid_passkey',
    'passkey_challenge_expired',
    'user_account_disabled',
    'bad_credentials',
  ])('keeps the passkey in the browser on %s', async (code) => {
    submit.mockRejectedValue({ code });
    await renderWithPrefetchedChallenge();
    await start();

    expect(webauthn.signalUnknownPasskey).not.toHaveBeenCalled();
    expect(assertion.failure).toEqual({ kind: 'api', code });
  });

  it('keeps the passkey in the browser when the prompt is cancelled', async () => {
    webauthn.getPasskeyAssertion.mockRejectedValue(
      new DOMException('cancelled', 'NotAllowedError')
    );
    await renderWithPrefetchedChallenge();
    await start();

    expect(submit).not.toHaveBeenCalled();
    expect(webauthn.signalUnknownPasskey).not.toHaveBeenCalled();
    expect(assertion.failure).toBeUndefined();
  });
});
