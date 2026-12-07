import { internalFetch, login, v2apiFetch } from './apiCalls/common';
import { appsTestData } from './apiCalls/testData/testData';
import { TestDataStandardResponse } from './apiCalls/testData/generator';

export const OWNED_APPS_OWNER = 'apps-test-owner@test.com';

// Mirrors E2eTestAppsRemover: only apps with this id prefix are removed on clean.
export const TEST_APP_ID_PREFIX = 'e2e-';

export const LIFECYCLE_REJECTS_DELIVERY = 500;

// Mirrors AppSecretService.MAX_LIVE_SECRETS; the seeded rotate-cap app has this many.
export const MAX_LIVE_SECRETS = 3;

export type HostedManifest = {
  manifestUrl: string;
};

export type OwnerOrganization = {
  id: number;
  slug: string;
};

type OwnedAppsTestData = Pick<
  typeof appsTestData,
  'clean' | 'generateStandard'
>;

type ManifestOverrides = {
  id?: string;
  name?: string;
  version?: string;
  baseUrl?: string;
  scopes?: string[];
};

export const appManifest = (key: string, overrides: ManifestOverrides = {}) =>
  JSON.stringify({
    id: `${TEST_APP_ID_PREFIX}${key}`,
    name: `E2E ${key}`,
    version: '1.0.0',
    baseUrl: `{{host}}/${key}`,
    scopes: ['translations.view', 'keys.view'],
    modules: {
      'project-dashboard-page': [
        { key: 'home', title: 'Home', icon: '🏠', entry: '/' },
      ],
    },
    ...overrides,
  });

export const hostManifest = (
  key: string,
  manifest: string,
  lifecycleStatus = 200
) =>
  internalFetch(`e2e-data/apps/manifest-host/${key}`, {
    method: 'PUT',
    body: { manifest, lifecycleStatus },
  }).then((res) => res.body as HostedManifest);

export const rejectLifecycleDeliveries = (key: string) =>
  hostManifest(key, appManifest(key), LIFECYCLE_REJECTS_DELIVERY);

export const resetManifestHost = () =>
  internalFetch('e2e-data/apps/manifest-host', { method: 'DELETE' });

export const setupOwnedAppsData = (data: OwnedAppsTestData = appsTestData) => {
  data.clean();
  resetManifestHost();
  return data.generateStandard().then((res) => {
    const organization = getOwnerOrganization(res.body);
    return login(OWNED_APPS_OWNER).then(() => organization);
  });
};

export const cleanupOwnedAppsData = (
  data: OwnedAppsTestData = appsTestData
) => {
  data.clean();
  resetManifestHost();
};

export const registerAppViaApi = (
  organizationId: number,
  manifestUrl: string
) =>
  v2apiFetch(`organizations/${organizationId}/owned-apps`, {
    method: 'POST',
    body: { manifestUrl, install: true },
  });

export const findSeededAppId = (organizationId: number, key: string) =>
  v2apiFetch(`organizations/${organizationId}/owned-apps`).then((res) => {
    const apps: { id: number; appId: string }[] =
      res.body?._embedded?.ownedApps ?? [];
    const app = apps.find((a) => a.appId === `${TEST_APP_ID_PREFIX}${key}`);
    if (!app) {
      throw new Error(`Seeded app "${key}" not found in owned apps`);
    }
    return app.id;
  });

const getOwnerOrganization = (
  data: TestDataStandardResponse
): OwnerOrganization => {
  const organization = data.organizations.find(
    (o) => o.name === OWNED_APPS_OWNER
  );
  if (!organization) {
    throw new Error('Owner organization not found in apps test data');
  }
  return organization;
};
