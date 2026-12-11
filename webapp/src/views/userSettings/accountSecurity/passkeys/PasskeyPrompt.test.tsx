import { act } from 'react';
import { createRoot, Root } from 'react-dom/client';

import { PasskeyPrompt } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeyPrompt';

type Step = 'confirm' | 'create' | undefined;

const state = vi.hoisted(() => ({
  trigger: undefined as 'SIGN_IN' | 'STEP_UP' | undefined,
  step: undefined as Step,
  onRegistered: undefined as (() => Promise<unknown>) | undefined,
  skip: vi.fn(),
  refetchInitialData: vi.fn(),
  invalidate: vi.fn(),
  openRegistration: vi.fn(),
  closePrompt: vi.fn(),
}));

vi.mock(
  'tg.views/userSettings/accountSecurity/passkeys/usePasskeyPrompt',
  () => ({
    usePasskeyPrompt: () => ({
      trigger: state.trigger,
      close: state.closePrompt,
    }),
  })
);

vi.mock(
  'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration',
  () => ({
    usePasskeyRegistration: ({
      onRegistered,
    }: {
      onRegistered: () => Promise<unknown>;
    }) => {
      state.onRegistered = onRegistered;
      return { step: state.step, open: state.openRegistration };
    },
  })
);

vi.mock(
  'tg.views/userSettings/accountSecurity/passkeys/AddPasskeyDialog',
  () => ({
    AddPasskeyDialog: ({ registration }: { registration: { step: Step } }) =>
      registration.step ? <div data-cy="passkey-add-dialog" /> : null,
  })
);

vi.mock('tg.globalContext/GlobalContext', () => ({
  useGlobalActions: () => ({ refetchInitialData: state.refetchInitialData }),
}));

vi.mock('tg.service/http/useQueryApi', () => ({
  useApiMutation: () => ({ mutateAsync: state.skip }),
  invalidateUrlPrefix: state.invalidate,
}));

vi.mock('react-query', () => ({
  useQueryClient: () => ({}),
}));

vi.mock('@tolgee/react', () => ({
  T: ({ keyName }: { keyName: string }) => keyName,
}));

const DIALOG = '[data-cy="passkey-prompt-dialog"]';
const ADD = '[data-cy="passkey-prompt-add"]';
const NOT_NOW = '[data-cy="passkey-prompt-not-now"]';

const skipOf = (trigger: string) => ({
  content: { 'application/json': { trigger } },
});

describe('PasskeyPrompt', () => {
  let root: Root | undefined;
  let container: HTMLElement;

  const render = () => {
    if (!root) {
      container = document.createElement('div');
      root = createRoot(container);
    }
    act(() => root!.render(<PasskeyPrompt />));
  };

  const click = (selector: string) =>
    act(() => {
      document.querySelector<HTMLElement>(selector)!.click();
    });

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    state.trigger = undefined;
    state.step = undefined;
    state.skip.mockReset().mockResolvedValue(undefined);
    state.refetchInitialData.mockReset().mockResolvedValue(undefined);
    state.invalidate.mockReset();
    state.openRegistration.mockReset().mockImplementation(() => {
      state.step = 'confirm';
    });
    state.closePrompt.mockReset().mockImplementation(() => {
      state.trigger = undefined;
    });
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
  });

  it('renders nothing visible without a trigger', () => {
    render();
    expect(document.querySelector(DIALOG)).toBeNull();
  });

  it('marks the dialog with the trigger it answers', () => {
    state.trigger = 'STEP_UP';
    render();
    expect(
      document.querySelector(DIALOG)!.getAttribute('data-cy-trigger')
    ).toBe('STEP_UP');
  });

  it.each(['SIGN_IN', 'STEP_UP'] as const)(
    'records a skip of %s on "Not now" and refetches the user',
    async (trigger) => {
      state.trigger = trigger;
      render();
      await click(NOT_NOW);
      expect(state.skip).toHaveBeenCalledTimes(1);
      expect(state.skip).toHaveBeenCalledWith(skipOf(trigger));
      expect(state.closePrompt).toHaveBeenCalled();
      expect(state.refetchInitialData).toHaveBeenCalled();
    }
  );

  it('stays open when clicked outside', () => {
    state.trigger = 'SIGN_IN';
    render();
    const backdrop = document.querySelector<HTMLElement>(
      '.MuiDialog-container'
    )!;
    act(() => {
      backdrop.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
      backdrop.click();
    });
    expect(state.skip).not.toHaveBeenCalled();
    expect(state.closePrompt).not.toHaveBeenCalled();
  });

  it('records a skip on Escape', () => {
    state.trigger = 'SIGN_IN';
    render();
    act(() => {
      document
        .querySelector(DIALOG)!
        .dispatchEvent(
          new KeyboardEvent('keydown', { key: 'Escape', bubbles: true })
        );
    });
    expect(state.skip).toHaveBeenCalledWith(skipOf('SIGN_IN'));
    expect(state.closePrompt).toHaveBeenCalled();
  });

  it('opens the add passkey dialog without recording a skip', () => {
    state.trigger = 'SIGN_IN';
    render();
    click(ADD);
    render();
    expect(state.openRegistration).toHaveBeenCalledTimes(1);
    expect(state.closePrompt).toHaveBeenCalled();
    expect(
      container.querySelector('[data-cy="passkey-add-dialog"]')
    ).not.toBeNull();
    expect(state.skip).not.toHaveBeenCalled();
  });

  it('records a skip when the add passkey dialog is left without a passkey', () => {
    state.trigger = 'STEP_UP';
    render();
    click(ADD);
    render();
    state.step = undefined;
    render();
    expect(state.skip).toHaveBeenCalledTimes(1);
    expect(state.skip).toHaveBeenCalledWith(skipOf('STEP_UP'));
  });

  it('refetches the user instead of recording a skip once the passkey is added', () => {
    state.trigger = 'SIGN_IN';
    render();
    click(ADD);
    render();
    state.step = undefined;
    state.onRegistered!();
    render();
    expect(state.skip).not.toHaveBeenCalled();
    expect(state.refetchInitialData).toHaveBeenCalledTimes(1);
    expect(state.invalidate).toHaveBeenCalledWith(
      expect.anything(),
      '/v2/user/passkeys'
    );
  });
});
