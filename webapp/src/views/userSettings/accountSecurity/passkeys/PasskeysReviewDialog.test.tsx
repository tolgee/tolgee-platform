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
});
