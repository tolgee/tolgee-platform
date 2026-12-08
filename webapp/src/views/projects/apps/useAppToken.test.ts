import {
  getRefreshDelay,
  isAppTokenFailed,
} from 'tg.views/projects/apps/useAppToken';

const NOW = 1_700_000_000_000;

const tokenWithPayload = (payload: Record<string, unknown>) =>
  `header.${btoa(JSON.stringify(payload))}.signature`;

describe('getRefreshDelay', () => {
  beforeEach(() => {
    vi.spyOn(Date, 'now').mockReturnValue(NOW);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('returns false without a token', () => {
    expect(getRefreshDelay(undefined)).toBe(false);
  });

  it('falls back to a fixed delay for an unparsable token', () => {
    expect(getRefreshDelay('not-a-jwt')).toBe(300_000);
  });

  it('falls back to a fixed delay when the token carries no exp', () => {
    expect(getRefreshDelay(tokenWithPayload({ sub: '1' }))).toBe(300_000);
  });

  it('schedules the mint a minute before the exp', () => {
    const exp = NOW / 1000 + 3600;
    expect(getRefreshDelay(tokenWithPayload({ exp }))).toBe(3600_000 - 60_000);
  });

  it('never schedules sooner than the 5s floor', () => {
    const exp = NOW / 1000 + 30;
    expect(getRefreshDelay(tokenWithPayload({ exp }))).toBe(5_000);
  });

  it('uses the floor for an already expired token', () => {
    const exp = NOW / 1000 - 10;
    expect(getRefreshDelay(tokenWithPayload({ exp }))).toBe(5_000);
  });
});

describe('isAppTokenFailed', () => {
  it('fails without an organization to mint for', () => {
    expect(
      isAppTokenFailed({
        organizationId: null,
        hasMintError: false,
        heldToken: null,
      })
    ).toBe(true);
  });

  it('fails when minting errors before any token was held', () => {
    expect(
      isAppTokenFailed({
        organizationId: 3,
        hasMintError: true,
        heldToken: null,
      })
    ).toBe(true);
  });

  it('stays usable when a background re-mint fails while a token is held', () => {
    expect(
      isAppTokenFailed({
        organizationId: 3,
        hasMintError: true,
        heldToken: 'token-1',
      })
    ).toBe(false);
  });

  it('does not fail without an error', () => {
    expect(
      isAppTokenFailed({
        organizationId: 3,
        hasMintError: false,
        heldToken: null,
      })
    ).toBe(false);
  });
});
