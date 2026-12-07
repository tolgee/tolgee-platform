import { internalFetch, v2apiFetch } from './apiCalls/common';
import { TestDataStandardResponse } from './apiCalls/testData/generator';

export const OWNED_APPS_OWNER = 'apps-test-owner@test.com';

export type HostedManifest = {
  host: string;
  baseUrl: string;
  manifestUrl: string;
};

type ManifestOverrides = {
  id?: string;
  name?: string;
  version?: string;
  baseUrl?: string;
  scopes?: string[];
};

export const appManifest = (key: string, overrides: ManifestOverrides = {}) =>
  JSON.stringify({
    id: `e2e-${key}`,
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

export const resetManifestHost = () =>
  internalFetch('e2e-data/apps/manifest-host', { method: 'DELETE' });

export const registerAppViaApi = (
  organizationId: number,
  manifestUrl: string
) =>
  v2apiFetch(`organizations/${organizationId}/owned-apps`, {
    method: 'POST',
    body: { manifestUrl, install: true },
  });

export const rotateSecretViaApi = (
  organizationId: number,
  appId: number,
  graceSeconds = 86400
) =>
  v2apiFetch(
    `organizations/${organizationId}/owned-apps/${appId}/secrets/rotate`,
    {
      method: 'POST',
      body: { graceSeconds },
    }
  );

export const getOwnerOrganization = (data: TestDataStandardResponse) => {
  const organization = data.organizations.find(
    (o) => o.name === OWNED_APPS_OWNER
  );
  if (!organization) {
    throw new Error('Owner organization not found in apps test data');
  }
  return organization;
};
