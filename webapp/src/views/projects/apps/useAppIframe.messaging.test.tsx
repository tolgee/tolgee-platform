import React, { act } from 'react';
import { createRoot, Root } from 'react-dom/client';
import { createTheme, ThemeProvider } from '@mui/material';

import {
  useAppIframe,
  UseAppIframeOptions,
  UseAppIframeResult,
} from 'tg.views/projects/apps/useAppIframe';

const tokenState = vi.hoisted(() => ({
  token: null as string | null,
  failed: false,
}));

vi.mock('tg.views/projects/apps/useAppToken', () => ({
  useAppToken: () => ({ ...tokenState }),
}));

const APP_ORIGIN = 'https://app.example.com';

const OPTIONS: UseAppIframeOptions = {
  installId: 1,
  projectId: 2,
  organizationId: 3,
  baseUrl: `${APP_ORIGIN}/base/`,
  entry: 'index.html',
};

(globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;

describe('useAppIframe messaging', () => {
  let root: Root;
  let container: HTMLDivElement;
  let result: { current: UseAppIframeResult };
  let rerender: (opts?: UseAppIframeOptions) => void;
  let rerenderWithMode: (mode: 'light' | 'dark') => void;
  let postMessage: ReturnType<
    typeof vi.fn<(message: any, target?: any) => void>
  >;

  const render = (options: UseAppIframeOptions = OPTIONS) => {
    const Probe = ({ opts }: { opts: UseAppIframeOptions }) => {
      result.current = useAppIframe(opts);
      return null;
    };
    act(() => {
      root.render(<Probe opts={options} />);
    });
    rerender = (opts: UseAppIframeOptions = options) =>
      act(() => {
        root.render(<Probe opts={{ ...opts }} />);
      });
  };

  const renderWithMode = (
    mode: 'light' | 'dark',
    options: UseAppIframeOptions = OPTIONS
  ) => {
    const Probe = ({ opts }: { opts: UseAppIframeOptions }) => {
      result.current = useAppIframe(opts);
      return null;
    };
    const renderMode = (nextMode: 'light' | 'dark') =>
      act(() => {
        root.render(
          <ThemeProvider
            theme={createTheme({ palette: { mode: nextMode } as any })}
          >
            <Probe opts={{ ...options }} />
          </ThemeProvider>
        );
      });
    renderMode(mode);
    rerenderWithMode = renderMode;
  };

  const attachIframe = () => {
    postMessage = vi.fn<(message: any, target?: any) => void>();
    (result.current.iframeRef as any).current = {
      contentWindow: window,
    };
    vi.spyOn(window, 'postMessage').mockImplementation(
      (message: any, target?: any) => {
        postMessage(message, target);
      }
    );
  };

  const dispatchFromApp = (data: unknown, origin = APP_ORIGIN) => {
    act(() => {
      window.dispatchEvent(
        new MessageEvent('message', { data, origin, source: window })
      );
    });
  };

  const sentMessages = () => postMessage.mock.calls.map(([message]) => message);

  beforeEach(() => {
    tokenState.token = 'token-1';
    tokenState.failed = false;
    result = { current: undefined as any };
    container = document.createElement('div');
    document.body.appendChild(container);
    root = createRoot(container);
  });

  afterEach(() => {
    act(() => {
      root.unmount();
    });
    container.remove();
    vi.restoreAllMocks();
  });

  it('sends no init before the app posts ready', () => {
    tokenState.token = null;
    render();
    attachIframe();
    tokenState.token = 'token-1';
    rerender();
    expect(postMessage).not.toHaveBeenCalled();
  });

  it('sends init when the token arrives only after ready', () => {
    tokenState.token = null;
    render();
    attachIframe();
    dispatchFromApp({ type: 'tolgee-app:ready' });
    expect(postMessage).not.toHaveBeenCalled();

    tokenState.token = 'token-1';
    rerender();

    const inits = sentMessages().filter((m) => m.type === 'tolgee-app:init');
    expect(inits).toHaveLength(1);
    expect(inits[0].token).toBe('token-1');
  });

  it('ignores a ready message from a foreign origin', () => {
    render();
    attachIframe();
    dispatchFromApp({ type: 'tolgee-app:ready' }, 'https://evil.example.com');
    expect(postMessage).not.toHaveBeenCalled();
  });

  it('answers ready with an init carrying the token, protocol version and app origin', () => {
    render();
    attachIframe();
    dispatchFromApp({ type: 'tolgee-app:ready' });

    expect(postMessage).toHaveBeenCalledTimes(1);
    const [message, targetOrigin] = postMessage.mock.calls[0];
    expect(targetOrigin).toBe(APP_ORIGIN);
    expect(message).toMatchObject({
      type: 'tolgee-app:init',
      protocolVersion: 1,
      token: 'token-1',
      organizationId: 3,
      projectId: 2,
    });
  });

  it('re-sends init with the current token when the app posts ready again', () => {
    render();
    attachIframe();
    dispatchFromApp({ type: 'tolgee-app:ready' });
    tokenState.token = 'token-2';
    rerender();
    dispatchFromApp({ type: 'tolgee-app:ready' });

    const inits = sentMessages().filter((m) => m.type === 'tolgee-app:init');
    expect(inits).toHaveLength(2);
    expect(inits[1].token).toBe('token-2');
  });

  it('posts exactly one token-changed when a re-minted token arrives after init', () => {
    render();
    attachIframe();
    dispatchFromApp({ type: 'tolgee-app:ready' });

    tokenState.token = 'token-2';
    rerender();
    rerender();

    const tokenChanged = sentMessages().filter(
      (m) => m.type === 'tolgee-app:token-changed'
    );
    expect(tokenChanged).toHaveLength(1);
    expect(tokenChanged[0].token).toBe('token-2');
    expect(postMessage.mock.calls.map(([, origin]) => origin)).toContain(
      APP_ORIGIN
    );
  });

  it('sends no init to a new page after a switch until that page posts ready', () => {
    render();
    attachIframe();
    dispatchFromApp({ type: 'tolgee-app:ready' });
    expect(
      sentMessages().filter((m) => m.type === 'tolgee-app:init')
    ).toHaveLength(1);

    tokenState.token = 'token-2';
    rerender({ ...OPTIONS, installId: 9, entry: 'other.html' });
    expect(
      sentMessages().filter((m) => m.type === 'tolgee-app:init')
    ).toHaveLength(1);
    expect(
      sentMessages().filter((m) => m.type === 'tolgee-app:token-changed')
    ).toHaveLength(0);

    dispatchFromApp({ type: 'tolgee-app:ready' });
    const inits = sentMessages().filter((m) => m.type === 'tolgee-app:init');
    expect(inits).toHaveLength(2);
    expect(inits[1].token).toBe('token-2');
  });

  it('posts no theme-changed before init was sent', () => {
    renderWithMode('light');
    attachIframe();
    rerenderWithMode('dark');
    expect(
      sentMessages().filter((m) => m.type === 'tolgee-app:theme-changed')
    ).toHaveLength(0);
  });

  it('posts exactly one theme-changed when the palette mode changes after init', () => {
    renderWithMode('light');
    attachIframe();
    dispatchFromApp({ type: 'tolgee-app:ready' });
    rerenderWithMode('dark');

    const themeChanged = sentMessages().filter(
      (m) => m.type === 'tolgee-app:theme-changed'
    );
    expect(themeChanged).toHaveLength(1);
    expect(themeChanged[0].theme.mode).toBe('dark');
  });

  it('sends no token-changed before init was ever sent', () => {
    render();
    attachIframe();
    tokenState.token = 'token-2';
    rerender();

    expect(
      sentMessages().filter((m) => m.type === 'tolgee-app:token-changed')
    ).toHaveLength(0);
  });
});
