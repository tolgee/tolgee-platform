import { internalFetch, login, v2apiFetch } from './apiCalls/common';
import { TestDataStandardResponse } from './apiCalls/testData/generator';
import {
  getOwnerOrganization,
  OwnedAppsTestData,
  OWNED_APPS_OWNER,
  OwnerOrganization,
  resetManifestHost,
  TEST_APP_ID_PREFIX,
} from './ownedApps';

const INIT_REPORT_ATTEMPTS = 40;
const INIT_REPORT_POLL_MS = 250;

export type ProjectAppsContext = {
  organization: OwnerOrganization;
  projectId: number;
};

export type AppInitReport = {
  tokenPresent: boolean;
  protocolVersion: number;
  projectId: number;
  organizationId: number;
};

export const setupProjectAppsData = (data: OwnedAppsTestData) => {
  data.clean();
  resetManifestHost();
  return data.generateStandard().then((res) => {
    const context: ProjectAppsContext = {
      organization: getOwnerOrganization(res.body),
      projectId: getSeededProjectId(res.body),
    };
    return login(OWNED_APPS_OWNER).then(() => context);
  });
};

export const findSeededInstallId = (organizationId: number, key: string) =>
  v2apiFetch(`organizations/${organizationId}/apps`).then((res) => {
    const installs: { id: number; appId: string }[] =
      res.body?._embedded?.appInstalls ?? [];
    const install = installs.find(
      (i) => i.appId === `${TEST_APP_ID_PREFIX}${key}`
    );
    if (!install) {
      throw new Error(`Seeded install "${key}" not found in installed apps`);
    }
    return install.id;
  });

export const waitForAppInitReport = (
  key: string,
  attempt = 0
): Cypress.Chainable<AppInitReport> =>
  internalFetch(`e2e-data/apps/manifest-host/${key}/init-report`).then(
    (res) => {
      const report = (res.body as { report?: string })?.report;
      if (report) {
        return cy.wrap(JSON.parse(report) as AppInitReport, { log: false });
      }
      if (attempt >= INIT_REPORT_ATTEMPTS) {
        throw new Error(
          `The app page never reported a received init ("${key}")`
        );
      }
      return cy
        .wait(INIT_REPORT_POLL_MS, { log: false })
        .then(() => waitForAppInitReport(key, attempt + 1));
    }
  );

const getSeededProjectId = (data: TestDataStandardResponse): number => {
  const project = data.projects.find((p) => p.name === 'test_project');
  if (!project) {
    throw new Error('Seeded project not found in apps test data');
  }
  return project.id;
};
