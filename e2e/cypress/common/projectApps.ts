import { internalFetch, v2apiFetch } from './apiCalls/common';
import { TestDataStandardResponse } from './apiCalls/testData/generator';
import {
  OwnedAppsTestData,
  OwnerOrganization,
  getOwnerOrganization,
  seedAndLogin,
  TEST_APP_ID_PREFIX,
} from './ownedApps';

const MESSAGE_ATTEMPTS = 40;
const MESSAGE_POLL_MS = 250;

export type ProjectAppsContext = {
  organization: OwnerOrganization;
  projectId: number;
};

export type AppPageMessage = {
  type: string;
  tokenPresent?: boolean;
  protocolVersion?: number;
  projectId?: number;
  organizationId?: number;
};

// Served by E2eAppManifestHost at <base>/{key}/page; Cypress cannot look inside the
// cross-origin iframe, so the page reports every protocol message back over HTTP instead.
export const APP_PAGE_HTML = `<!doctype html>
<html>
<body>
<p>e2e app dashboard page</p>
<script>
  window.addEventListener('message', (event) => {
    const data = event.data;
    if (!data || typeof data.type !== 'string' || !data.type.startsWith('tolgee-app:')) {
      return;
    }
    const { token, ...rest } = data;
    fetch('report', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ ...rest, tokenPresent: Boolean(token) }),
    });
  });
  window.parent.postMessage({ type: 'tolgee-app:ready' }, '*');
</script>
</body>
</html>`;

export const setupProjectAppsData = (data: OwnedAppsTestData) =>
  seedAndLogin(data).then(
    (body): ProjectAppsContext => ({
      organization: getOwnerOrganization(body),
      projectId: getSeededProjectId(body),
    })
  );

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

export const hostAppPage = (key: string, html = APP_PAGE_HTML) =>
  internalFetch(`e2e-data/apps/manifest-host/${key}/page`, {
    method: 'PUT',
    body: { html },
  });

export const waitForAppMessage = (
  key: string,
  type: string,
  attempt = 0
): Cypress.Chainable<AppPageMessage> =>
  internalFetch(`e2e-data/apps/manifest-host/${key}/messages`).then((res) => {
    const raw = (res.body as { messages?: string[] })?.messages ?? [];
    const message = raw
      .map((item) => JSON.parse(item) as AppPageMessage)
      .find((m) => m.type === type);
    if (message) {
      return cy.wrap(message, { log: false });
    }
    if (attempt >= MESSAGE_ATTEMPTS) {
      throw new Error(
        `The app page never reported a "${type}" message ("${key}")`
      );
    }
    return cy
      .wait(MESSAGE_POLL_MS, { log: false })
      .then(() => waitForAppMessage(key, type, attempt + 1));
  });

const getSeededProjectId = (data: TestDataStandardResponse): number => {
  const project = data.projects.find((p) => p.name === 'test_project');
  if (!project) {
    throw new Error('Seeded project not found in apps test data');
  }
  return project.id;
};
