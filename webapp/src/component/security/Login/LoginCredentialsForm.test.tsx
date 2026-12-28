import { act, ReactNode } from 'react';
import { createRoot, Root } from 'react-dom/client';

import { LoginCredentialsForm } from 'tg.component/security/Login/LoginCredentialsForm';

const state = vi.hoisted(() => ({
  auth: {
    loginLoadable: { isLoading: false },
    redirectSsoUrlLoadable: { isLoading: false },
    passkeyLoginLoadable: { isLoading: false },
  },
}));

const loginRedirectSso = vi.fn();

vi.mock('@tolgee/react', () => ({
  T: ({ keyName }: { keyName: string }) => keyName,
  useTranslate: () => ({ t: (key: string) => key }),
}));

vi.mock('react-router-dom', () => ({
  Link: ({ children }: { children: ReactNode }) => <a>{children}</a>,
}));

vi.mock('tg.globalContext/helpers', () => ({
  useConfig: () => ({
    nativeEnabled: true,
    authMethods: {
      ssoOrganizations: { enabled: false },
      ssoGlobal: { enabled: true, domain: 'sso.test' },
    },
  }),
}));

vi.mock('tg.globalContext/GlobalContext', () => ({
  useGlobalActions: () => ({ login: vi.fn(), loginRedirectSso }),
  useGlobalContext: (selector: (c: unknown) => unknown) =>
    selector({ auth: state.auth }),
}));

vi.mock('tg.hooks/useOAuthServices', () => ({
  useOAuthServices: () => [
    {
      id: 'github',
      authenticationUrl: '#github',
      buttonIcon: null,
      loginButtonTitle: 'GitHub',
    },
  ],
}));

vi.mock('tg.component/common/form/StandardForm', () => ({
  StandardForm: ({
    submitButtons,
    children,
  }: {
    submitButtons: ReactNode;
    children: ReactNode;
  }) => (
    <>
      {children}
      {submitButtons}
    </>
  ),
}));

vi.mock('tg.component/common/form/fields/TextField', () => ({
  TextField: ({ name, type, InputProps }: any) => (
    <>
      <input name={name} type={type} />
      {InputProps?.endAdornment}
    </>
  ),
}));

const SIGN_IN_BUTTONS = [
  '[data-cy="login-button"]',
  '[data-cy="login-provider"][data-cy-provider="sso"]',
  '[data-cy="login-provider"][data-cy-provider="github"]',
];

describe('LoginCredentialsForm', () => {
  let root: Root | undefined;
  let container: HTMLElement;
  const clearFailure = vi.fn();

  const render = () => {
    container = document.createElement('div');
    root = createRoot(container);
    act(() =>
      root!.render(
        <LoginCredentialsForm
          credentialsRef={{ current: { username: '', password: '' } }}
          onMfaEnabled={() => {}}
          passkey={{
            pending: false,
            conditionalAvailable: false,
            start: () => {},
            clearFailure,
          }}
        />
      )
    );
  };

  const get = (selector: string) =>
    container.querySelector<HTMLElement>(selector)!;

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    state.auth.passkeyLoginLoadable.isLoading = false;
    vi.clearAllMocks();
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
  });

  it('clears the passkey failure when the SSO sign-in starts', () => {
    render();
    act(() => get(SIGN_IN_BUTTONS[1]).click());

    expect(clearFailure).toHaveBeenCalledTimes(1);
    expect(loginRedirectSso).toHaveBeenCalledWith('sso.test');
  });

  it('clears the passkey failure when an OAuth sign-in starts', () => {
    render();
    act(() => get(SIGN_IN_BUTTONS[2]).click());

    expect(clearFailure).toHaveBeenCalledTimes(1);
  });

  it.each(SIGN_IN_BUTTONS)(
    'disables %s while a passkey sign-in is being submitted',
    (selector) => {
      render();
      expect(get(selector).matches('.Mui-disabled')).toBe(false);

      state.auth.passkeyLoginLoadable.isLoading = true;
      act(() => root!.unmount());
      render();
      expect(get(selector).matches('.Mui-disabled')).toBe(true);
    }
  );

  it('shows and hides the password with the eye button', () => {
    render();
    const input = () => get('input[name="password"]');
    expect(input().getAttribute('type')).toBe('password');

    act(() => get('[data-cy="password-visibility-toggle"]').click());
    expect(input().getAttribute('type')).toBe('text');

    act(() => get('[data-cy="password-visibility-toggle"]').click());
    expect(input().getAttribute('type')).toBe('password');
  });
});
