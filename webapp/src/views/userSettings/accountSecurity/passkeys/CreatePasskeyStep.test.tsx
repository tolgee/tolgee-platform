import { act } from 'react';
import { createRoot, Root } from 'react-dom/client';

import { CreatePasskeyStep } from 'tg.views/userSettings/accountSecurity/passkeys/CreatePasskeyStep';
import { PasskeyRegistration } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration';
import { PasskeyFailure } from 'tg.component/security/passkeys/PasskeyFailureMessage';

vi.mock('@tolgee/react', () => ({
  T: ({ keyName }: { keyName: string }) => keyName,
}));

const CONFIRMED = '[data-cy="passkey-add-confirmed"]';
const CREATE_BUTTON = '[data-cy="passkey-add-create-button"]';
const CANCEL_BUTTON = '[data-cy="global-form-cancel-button"]';

describe('CreatePasskeyStep', () => {
  let root: Root | undefined;
  let container: HTMLElement;

  const close = vi.fn();

  const render = (failure?: PasskeyFailure, creating = false) => {
    container = document.createElement('div');
    root = createRoot(container);
    const registration = {
      creating,
      failure,
      createPasskey: vi.fn(),
      close,
    } as unknown as PasskeyRegistration;
    act(() => root!.render(<CreatePasskeyStep registration={registration} />));
  };

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
  });

  it('tells the user the identity is confirmed', () => {
    render();
    expect(container.querySelector(CONFIRMED)).not.toBeNull();
    expect(container.querySelector(CREATE_BUTTON)).not.toBeNull();
  });

  it('cancels while the browser prompt is still open', () => {
    render(undefined, true);
    const cancel = container.querySelector<HTMLButtonElement>(CANCEL_BUTTON)!;
    expect(cancel.disabled).toEqual(false);
    act(() => cancel.click());
    expect(close).toHaveBeenCalledTimes(1);
  });

  it('leaves the error alone on the screen and keeps the create button', () => {
    render({ kind: 'browser' });
    expect(container.querySelector(CONFIRMED)).toBeNull();
    expect(container.querySelector(CREATE_BUTTON)).not.toBeNull();
  });
});
