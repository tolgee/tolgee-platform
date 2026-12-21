import { act } from 'react';
import { createRoot, Root } from 'react-dom/client';

import {
  INVITATION_CODE_STORAGE_KEY,
  useAuthService,
} from 'tg.globalContext/useAuthService';

const LOGIN_URL = '/api/public/generatetoken';
const PASSKEY_LOGIN_URL = '/api/public/passkey/login';
const ACCEPT_INVITATION_URL = '/v2/invitations/{code}/accept';

const mocks = vi.hoisted(() => ({
  responses: {} as Record<string, Promise<unknown>>,
  setToken: vi.fn(),
}));

vi.mock('@tolgee/react', () => ({ T: () => null }));

vi.mock('react-query', () => ({
  useQueryClient: () => ({ clear: () => {} }),
}));

vi.mock('react-router-dom', () => ({
  useHistory: () => ({ replace: () => {}, location: {} }),
}));

vi.mock('tg.service/http/useQueryApi', () => ({
  useApiMutation: ({ url }: { url: string }) => ({
    mutateAsync: () => mocks.responses[url],
  }),
  useApiQuery: () => ({}),
}));

vi.mock('tg.service/TokenService', () => ({
  ADMIN_JWT_LOCAL_STORAGE_KEY: 'adminJwtToken',
  tokenService: {
    getToken: () => undefined,
    setToken: mocks.setToken,
    getAdminToken: () => localStorage.getItem('adminJwtToken'),
    disposeToken: () => {},
    getUserId: (token: string | undefined) => token && Number(token),
  },
}));

vi.mock('tg.service/SecurityService', () => ({ securityService: {} }));
vi.mock('tg.service/MessageService', () => ({ messageService: {} }));
vi.mock('tg.globalContext/useInitialDataService', () => ({}));

const initialData = {
  state: undefined,
  actions: {
    invalidateInitialData: async () => {},
    refetchInitialData: async () => {},
  },
} as unknown as Parameters<typeof useAuthService>[0];

describe('useAuthService', () => {
  let root: Root | undefined;
  let service: ReturnType<typeof useAuthService>;

  const Probe = () => {
    service = useAuthService(initialData);
    return null;
  };

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    mocks.responses = {};
    mocks.setToken.mockClear();
    root = createRoot(document.createElement('div'));
    act(() => root!.render(<Probe />));
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
  });

  it('returns to the admin account when impersonation started in another tab', () => {
    localStorage.setItem('adminJwtToken', '1');

    act(() => service.actions.exitDebugCustomerAccountOrLogout());

    expect(mocks.setToken).toHaveBeenCalledWith('1');
    expect(localStorage.getItem('adminJwtToken')).toBeNull();
  });

  it('ignores a password sign-in that completes after a newer passkey sign-in', async () => {
    let respondToPassword!: (response: unknown) => void;
    mocks.responses[LOGIN_URL] = new Promise((resolve) => {
      respondToPassword = resolve;
    });
    mocks.responses[PASSKEY_LOGIN_URL] = Promise.resolve({ accessToken: '2' });

    let passwordSignIn!: Promise<void>;
    await act(async () => {
      passwordSignIn = service.actions.login({ username: 'a', password: 'b' });
      await service.actions.loginWithPasskey({} as any);
    });
    expect(service.state.jwtToken).toBe('2');

    await act(async () => {
      respondToPassword({ accessToken: '1' });
      await passwordSignIn;
    });

    expect(service.state.jwtToken).toBe('2');
    expect(mocks.setToken).not.toHaveBeenCalledWith('1');
    expect(service.state.passkeyPromptEvent).toBeUndefined();
  });

  it('keeps a password sign-in that completes after a newer passkey sign-in failed', async () => {
    let respondToPassword!: (response: unknown) => void;
    mocks.responses[LOGIN_URL] = new Promise((resolve) => {
      respondToPassword = resolve;
    });
    mocks.responses[PASSKEY_LOGIN_URL] = Promise.reject({
      code: 'passkey_not_found',
    });

    let passwordSignIn!: Promise<void>;
    await act(async () => {
      passwordSignIn = service.actions.login({ username: 'a', password: 'b' });
      await service.actions.loginWithPasskey({} as any).catch(() => {});
    });

    await act(async () => {
      respondToPassword({ accessToken: '1' });
      await passwordSignIn;
    });

    expect(service.state.jwtToken).toBe('1');
  });

  it('drops a password sign-in superseded while it accepts an invitation', async () => {
    localStorage.setItem(INVITATION_CODE_STORAGE_KEY, 'code');
    act(() => root?.unmount());
    root = createRoot(document.createElement('div'));
    act(() => root!.render(<Probe />));
    let invitationAccepted!: (response: unknown) => void;
    mocks.responses[ACCEPT_INVITATION_URL] = new Promise((resolve) => {
      invitationAccepted = resolve;
    });
    mocks.responses[LOGIN_URL] = Promise.resolve({ accessToken: '1' });
    mocks.responses[PASSKEY_LOGIN_URL] = Promise.resolve({ accessToken: '2' });

    await act(async () => {
      const passwordSignIn = service.actions.login({
        username: 'a',
        password: 'b',
      });
      const passkeySignIn = service.actions.loginWithPasskey({} as any);
      invitationAccepted({});
      await Promise.all([passwordSignIn, passkeySignIn]);
    });

    expect(service.state.jwtToken).toBe('2');
    expect(service.state.passkeyPromptEvent).toBeUndefined();
    localStorage.removeItem(INVITATION_CODE_STORAGE_KEY);
  });
});
