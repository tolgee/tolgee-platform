import {
  getManifestHealth,
  isManifestHealthy,
} from 'tg.views/organizations/apps/ownedApps/manifestHealth';
import { components } from 'tg.service/apiSchema.generated';

type OwnedAppModel = components['schemas']['OwnedAppModel'];

const app = (overrides: Partial<OwnedAppModel>): OwnedAppModel =>
  ({
    manifestFailureCount: 0,
    unhealthySince: undefined,
    ...overrides,
  } as OwnedAppModel);

describe('getManifestHealth', () => {
  it.each([
    [0, undefined, 'healthy'],
    [1, undefined, 'failing'],
    [5, undefined, 'failing'],
    [0, 1700000000000, 'unhealthy'],
    [3, 1700000000000, 'unhealthy'],
  ] as const)(
    'failureCount=%s unhealthySince=%s -> %s',
    (manifestFailureCount, unhealthySince, expected) => {
      expect(
        getManifestHealth(app({ manifestFailureCount, unhealthySince }))
      ).toBe(expected);
    }
  );
});

describe('isManifestHealthy', () => {
  it('agrees with getManifestHealth', () => {
    expect(isManifestHealthy(app({}))).toBe(true);
    expect(isManifestHealthy(app({ manifestFailureCount: 1 }))).toBe(false);
    expect(isManifestHealthy(app({ unhealthySince: 1 }))).toBe(false);
  });
});
