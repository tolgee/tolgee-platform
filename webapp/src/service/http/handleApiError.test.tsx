import { beforeEach, describe, expect, it, vi } from 'vitest';
import { globalContext } from 'tg.globalContext/globalActions';
import { messageService } from 'tg.service/MessageService';
import { tokenService } from 'tg.service/TokenService';
import { handleApiError } from './handleApiError';

vi.mock('tg.service/MessageService', () => ({
  messageService: { error: vi.fn(), success: vi.fn() },
}));

vi.mock('@sentry/browser', () => ({ captureException: vi.fn() }));

describe('navigating away from a response the page cannot use', () => {
  const redirectTo = vi.fn();

  beforeEach(() => {
    vi.clearAllMocks();
    globalContext.actions = { redirectTo } as any;
    globalContext.authInfo = undefined;
  });

  it.each([403, 404])(
    'tells an admin with blocked access why a page is unavailable (%s)',
    (status) => {
      globalContext.authInfo = {
        isReadOnly: false,
        isAdminAccessBlocked: true,
        adminAccessBlockedMessage: 'Use the VPN',
      };

      handleApiError(respond(status), {}, {}, {});

      expect(messageService.error).toHaveBeenCalledTimes(1);
      expect(messageService.error).toHaveBeenCalledWith('Use the VPN');
    }
  );

  const respond = (status: number) => ({ status } as Response);

  it.each(['get', 'GET', undefined])(
    'redirects away from a forbidden GET sent as %s',
    (method) => {
      handleApiError(
        respond(403),
        { code: 'operation_not_permitted' },
        { method },
        {}
      );

      expect(redirectTo).toHaveBeenCalledTimes(1);
    }
  );

  it.each(['get', 'GET', undefined])(
    'redirects away from a missing GET sent as %s',
    (method) => {
      handleApiError(respond(404), {}, { method }, {});

      expect(redirectTo).toHaveBeenCalledTimes(1);
    }
  );

  it('explains blocked admin access instead of navigating away', () => {
    const refetchInitialData = vi.fn();
    globalContext.actions = { redirectTo, refetchInitialData } as any;

    handleApiError(
      respond(403),
      { code: 'admin_access_not_allowed_from_ip', params: ['Use the VPN'] },
      {},
      {}
    );

    expect(messageService.error).toHaveBeenCalledWith('Use the VPN');
    expect(refetchInitialData).toHaveBeenCalledTimes(1);
    expect(redirectTo).not.toHaveBeenCalled();
  });

  it('does not refetch initial data when they are refused themselves', () => {
    const exitDebugCustomerAccountOrLogout = vi.fn();
    const refetchInitialData = vi.fn();
    globalContext.actions = {
      exitDebugCustomerAccountOrLogout,
      refetchInitialData,
    } as any;

    handleApiError(
      { status: 403, url: 'http://localhost/v2/public/initial-data' } as any,
      { code: 'admin_access_not_allowed_from_ip' },
      {},
      {}
    );

    expect(exitDebugCustomerAccountOrLogout).toHaveBeenCalledTimes(1);
    expect(refetchInitialData).not.toHaveBeenCalled();
  });

  it('leaves the impersonated account when admin access is blocked', () => {
    const exitDebugCustomerAccountOrLogout = vi.fn();
    globalContext.actions = { exitDebugCustomerAccountOrLogout } as any;
    tokenService.setAdminToken('admin-token');

    handleApiError(
      respond(403),
      { code: 'admin_access_not_allowed_from_ip' },
      {},
      {}
    );
    tokenService.disposeAdminToken();

    expect(exitDebugCustomerAccountOrLogout).toHaveBeenCalledTimes(1);
  });

  it.each(['patch', 'PATCH', 'post', 'POST'])(
    'leaves the page alone when a %s is refused',
    (method) => {
      handleApiError(
        respond(403),
        { code: 'operation_not_permitted' },
        { method },
        {}
      );

      expect(redirectTo).not.toHaveBeenCalled();
    }
  );
});
