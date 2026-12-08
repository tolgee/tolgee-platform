import { act } from 'react';
import { createRoot } from 'react-dom/client';

import { PasskeysReviewDialog } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeysReviewDialog';

let isBeingImpersonated = false;
let passkeysReviewRequired = true;
let isSsoMigrationRequired = false;
let isEmailVerified = true;
let passkeysEnabled = true;
let passkeysQuery: Record<string, unknown> = {};
const refetch = vi.fn();

vi.mock('tg.globalContext/helpers', () => ({
  useUser: () => ({ id: 1, passkeysReviewRequired }),
  useConfig: () => ({ passkeysEnabled }),
  useIsBeingImpersonated: () => isBeingImpersonated,
  useIsSsoMigrationRequired: () => isSsoMigrationRequired,
  useIsEmailVerified: () => isEmailVerified,
}));

vi.mock('tg.globalContext/GlobalContext', () => ({
  useGlobalActions: () => ({ refetchInitialData: vi.fn() }),
}));

vi.mock('tg.service/http/useQueryApi', () => ({
  useApiQuery: () => ({ ...passkeysQuery, refetch }),
  useApiMutation: () => ({ mutateAsync: vi.fn() }),
}));

vi.mock('@tolgee/react', () => ({
  T: ({ keyName }: { keyName: string }) => keyName,
}));

vi.mock('tg.views/userSettings/accountSecurity/passkeys/PasskeyList', () => ({
  PasskeyList: () => null,
}));

vi.mock('tg.translationTools/TranslatedError', () => ({
  TranslatedError: ({ code }: { code: string }) => code,
}));

const DIALOG_SELECTOR = '[data-cy="passkeys-review-dialog"]';
const getByDataCy = (dataCy: string) =>
  document.querySelector<HTMLButtonElement>(`[data-cy="${dataCy}"]`);
const loaded = (passkeys: unknown[]) => ({
  isSuccess: true,
  data: { _embedded: { passkeys } },
});

const render = () => {
  const root = createRoot(document.createElement('div'));
  act(() => {
    root.render(<PasskeysReviewDialog />);
  });
  return root;
};

describe('PasskeysReviewDialog', () => {
  let root: ReturnType<typeof render> | undefined;

  beforeAll(() => {
    (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;
  });

  beforeEach(() => {
    isBeingImpersonated = false;
    passkeysReviewRequired = true;
    isSsoMigrationRequired = false;
    isEmailVerified = true;
    passkeysEnabled = true;
    passkeysQuery = { isLoading: true };
    refetch.mockClear();
  });

  afterEach(() => {
    act(() => root?.unmount());
    root = undefined;
  });

  it('opens for a user whose passkeys need a review', () => {
    root = render();
    expect(document.querySelector(DIALOG_SELECTOR)).not.toBeNull();
  });

  it('stays closed when no review is required', () => {
    passkeysReviewRequired = false;
    root = render();
    expect(document.querySelector(DIALOG_SELECTOR)).toBeNull();
  });

  it('stays closed in an impersonated session', () => {
    isBeingImpersonated = true;
    root = render();
    expect(document.querySelector(DIALOG_SELECTOR)).toBeNull();
  });

  it('stays closed while SSO migration is required', () => {
    isSsoMigrationRequired = true;
    root = render();
    expect(document.querySelector(DIALOG_SELECTOR)).toBeNull();
  });

  it('stays closed while the email is not verified', () => {
    isEmailVerified = false;
    root = render();
    expect(document.querySelector(DIALOG_SELECTOR)).toBeNull();
  });

  it('stays closed when passkeys are disabled', () => {
    passkeysEnabled = false;
    root = render();
    expect(document.querySelector(DIALOG_SELECTOR)).toBeNull();
  });

  it('does not let the user confirm while the passkeys are loading', () => {
    root = render();
    expect(getByDataCy('passkeys-review-confirm')!.disabled).toBe(true);
  });

  it('lets the user confirm the loaded passkeys', () => {
    passkeysQuery = loaded([{ id: 1 }]);
    root = render();
    expect(getByDataCy('passkeys-review-confirm')!.disabled).toBe(false);
    expect(getByDataCy('passkeys-review-empty')).toBeNull();
  });

  it('says there are no passkeys left only when the loaded list is empty', () => {
    passkeysQuery = loaded([]);
    root = render();
    expect(getByDataCy('passkeys-review-empty')).not.toBeNull();
    expect(getByDataCy('passkeys-review-confirm')!.disabled).toBe(false);
  });

  it('offers a retry instead of the confirmation when the passkeys fail to load', () => {
    passkeysQuery = { isError: true, error: { code: 'server_busy' } };
    root = render();
    expect(getByDataCy('passkeys-review-error')!.textContent).toContain(
      'server_busy'
    );
    expect(getByDataCy('passkeys-review-empty')).toBeNull();
    expect(getByDataCy('passkeys-review-confirm')).toBeNull();

    act(() => getByDataCy('passkeys-review-retry')!.click());
    expect(refetch).toHaveBeenCalledTimes(1);
  });
});
