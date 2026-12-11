import { appsProjectTestData } from '../../../common/apiCalls/testData/testData';
import { HOST } from '../../../common/constants';
import { gcy, gcyAdvanced } from '../../../common/shared';
import {
  cleanupOwnedAppsData,
  TEST_APP_ID_PREFIX,
} from '../../../common/ownedApps';
import {
  findSeededInstallId,
  hostAppPage,
  setupProjectAppsData,
  waitForAppMessage,
} from '../../../common/projectApps';

describe('Project apps enablement', () => {
  let organizationId: number;
  let projectId: number;

  beforeEach(() => {
    setupProjectAppsData(appsProjectTestData).then((context) => {
      organizationId = context.organization.id;
      projectId = context.projectId;
    });
  });

  after(() => {
    cleanupOwnedAppsData(appsProjectTestData);
  });

  const visitSettings = () => {
    cy.visit(`${HOST}/projects/${projectId}/manage/edit/apps`);
    gcy('project-settings-apps').should('be.visible');
  };

  const getToggle = (key: string) =>
    gcyAdvanced({
      value: 'project-settings-apps-item',
      'app-id': `${TEST_APP_ID_PREFIX}${key}`,
    }).findDcy('project-settings-apps-item-toggle');

  const getMenuItem = (installId: number) =>
    gcyAdvanced({
      value: 'project-menu-item-app',
      'app-install': String(installId),
    });

  it('enabling an app adds its page to the menu and the page completes the init handshake', () => {
    hostAppPage('dash');
    findSeededInstallId(organizationId, 'dash').then((installId) => {
      visitSettings();

      getToggle('dash').click();
      getMenuItem(installId).should('be.visible').click();

      cy.url().should('include', `/apps/${installId}/home`);
      gcy('project-app-page-iframe')
        .should('be.visible')
        .invoke('attr', 'src')
        .should('contain', '/dash/page');

      waitForAppMessage('dash', 'tolgee-app:init').then((report) => {
        expect(report.tokenPresent).to.eq(true);
        expect(report.protocolVersion).to.eq(1);
        expect(report.projectId).to.eq(projectId);
        expect(report.organizationId).to.eq(organizationId);
      });
    });
  });

  it('disabling an app removes its page from the menu', () => {
    findSeededInstallId(organizationId, 'dash-on').then((installId) => {
      visitSettings();
      getMenuItem(installId).should('be.visible');

      getToggle('dash-on').click();
      getMenuItem(installId).should('not.exist');
    });
  });

  it('shows the unknown page state for a module the app does not declare', () => {
    findSeededInstallId(organizationId, 'dash-on').then((installId) => {
      cy.visit(`${HOST}/projects/${projectId}/apps/${installId}/bogus`);
      gcy('project-app-page-missing').should('be.visible');
    });
  });
});
