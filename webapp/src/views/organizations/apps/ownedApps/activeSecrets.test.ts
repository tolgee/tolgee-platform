import {
  getActiveSecrets,
  getLastExpiryIfOnlyExpiringRemain,
} from 'tg.views/organizations/apps/ownedApps/activeSecrets';
import { components } from 'tg.service/apiSchema.generated';

type AppSecretModel = components['schemas']['AppSecretModel'];

const NOW = 1_700_000_000_000;

const secret = (overrides: Partial<AppSecretModel>): AppSecretModel =>
  ({
    id: 1,
    name: 'tgcs_****…01',
    createdAt: NOW - 1000,
    expiresAt: undefined,
    revokedAt: undefined,
    lastUsedAt: undefined,
    ...overrides,
  } as AppSecretModel);

describe('getActiveSecrets', () => {
  it('drops revoked secrets', () => {
    expect(getActiveSecrets([secret({ revokedAt: NOW - 10 })], NOW)).toEqual(
      []
    );
  });

  it('drops expired secrets', () => {
    expect(getActiveSecrets([secret({ expiresAt: NOW - 1 })], NOW)).toEqual([]);
  });

  it('drops a secret expiring exactly now', () => {
    expect(getActiveSecrets([secret({ expiresAt: NOW })], NOW)).toEqual([]);
  });

  it('keeps a secret without expiry and one still in its grace window', () => {
    const current = secret({ id: 1, createdAt: NOW - 100 });
    const expiring = secret({
      id: 2,
      createdAt: NOW - 200,
      expiresAt: NOW + 1,
    });
    expect(getActiveSecrets([current, expiring], NOW)).toHaveLength(2);
  });

  it('sorts newest first, so the current secret precedes the expiring ones', () => {
    const oldExpiring = secret({
      id: 1,
      createdAt: NOW - 300,
      expiresAt: NOW + 500,
    });
    const midExpiring = secret({
      id: 2,
      createdAt: NOW - 200,
      expiresAt: NOW + 500,
    });
    const current = secret({ id: 3, createdAt: NOW - 100 });
    expect(
      getActiveSecrets([oldExpiring, current, midExpiring], NOW).map(
        (s) => s.id
      )
    ).toEqual([3, 2, 1]);
  });
});

describe('getLastExpiryIfOnlyExpiringRemain', () => {
  const current = secret({ id: 1 });
  const expiringSoon = secret({ id: 2, expiresAt: NOW + 100 });
  const expiringLater = secret({ id: 3, expiresAt: NOW + 500 });

  it('returns undefined when a non-expiring secret remains', () => {
    expect(
      getLastExpiryIfOnlyExpiringRemain([current, expiringSoon], 2)
    ).toBeUndefined();
  });

  it('returns undefined when nothing remains', () => {
    expect(getLastExpiryIfOnlyExpiringRemain([current], 1)).toBeUndefined();
  });

  it('returns the latest expiry when several expiring secrets remain', () => {
    expect(
      getLastExpiryIfOnlyExpiringRemain(
        [current, expiringSoon, expiringLater],
        1
      )
    ).toBe(NOW + 500);
  });
});
