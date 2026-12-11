import { appsInstalledTestData } from '../../../common/apiCalls/testData/testData';
import { HOST } from '../../../common/constants';
import { confirmStandard, gcy, gcyAdvanced } from '../../../common/shared';
import {
  appManifest,
  cleanupOwnedAppsData,
  hostManifest,
  setupOwnedAppsData,
  TEST_APP_ID_PREFIX,
} from '../../../common/ownedApps';

describe('Installed apps', () => {
  let organizationSlug: string;

  beforeEach(() => {
    setupOwnedAppsData(appsInstalledTestData).then((organization) => {
      organizationSlug = organization.slug;
    });
  });

  after(() => {
    cleanupOwnedAppsData(appsInstalledTestData);
  });

  const visitList = () => {
    cy.visit(`${HOST}/organizations/${organizationSlug}/apps`);
    gcy('organization-installed-apps-section').should('be.visible');
  };

  const getItem = (key: string) =>
    gcyAdvanced({
      value: 'organization-installed-apps-item',
      'app-id': `${TEST_APP_ID_PREFIX}${key}`,
    });

  it('lists installed apps with page, granted and pending scope chips', () => {
    visitList();

    getItem('pending')
      .findDcy('organization-installed-apps-item-modules')
      .findDcyAdvanced({ value: 'app-chips-item', id: 'home' })
      .should('be.visible');
    getItem('pending')
      .findDcy('organization-installed-apps-item-scopes')
      .findDcyAdvanced({ value: 'app-chips-item', id: 'translations.view' })
      .should('be.visible');
    getItem('pending')
      .findDcy('organization-installed-apps-item-scopes')
      .findDcyAdvanced({ value: 'app-chips-item', id: 'keys.edit' })
      .should('be.visible');
    getItem('pending')
      .findDcy('organization-installed-apps-item-pending-scopes')
      .findDcyAdvanced({ value: 'app-chips-item', id: 'keys.view' })
      .should('be.visible');

    getItem('removable')
      .findDcy('organization-installed-apps-item-pending-scopes')
      .should('not.exist');
  });

  it('refreshes the app manifest and approves the scope diff', () => {
    hostManifest(
      'pending',
      appManifest('pending', { scopes: ['translations.view', 'keys.view'] })
    ).then(() => {
      visitList();

      getItem('pending')
        .findDcy('organization-installed-apps-item-refresh')
        .click();
      gcy('app-refresh-dialog').should('be.visible');

      gcy('app-refresh-scope-added')
        .findDcyAdvanced({ value: 'app-chips-item', id: 'keys.view' })
        .should('be.visible');
      gcy('app-refresh-scope-kept')
        .findDcyAdvanced({ value: 'app-chips-item', id: 'translations.view' })
        .should('be.visible');
      gcy('app-refresh-scope-removed')
        .findDcyAdvanced({ value: 'app-chips-item', id: 'keys.edit' })
        .should('be.visible');

      gcy('app-refresh-submit').click();
      gcy('app-refresh-dialog').should('not.exist');

      getItem('pending')
        .findDcy('organization-installed-apps-item-scopes')
        .findDcyAdvanced({ value: 'app-chips-item', id: 'keys.view' })
        .should('be.visible');
      getItem('pending')
        .findDcy('organization-installed-apps-item-pending-scopes')
        .should('not.exist');
    });
  });

  it('removes an installed app after confirmation', () => {
    visitList();
    cy.intercept('DELETE', '**/v2/organizations/*/apps/*').as('remove');

    getItem('removable')
      .findDcy('organization-installed-apps-item-remove')
      .click();
    confirmStandard();

    cy.wait('@remove').its('response.statusCode').should('eq', 200);
    getItem('removable').should('not.exist');
    getItem('pending').should('be.visible');
  });

  it('shows the load error and recovers on retry', () => {
    // A 400, because a 500 would also raise the full-screen GlobalError overlay.
    cy.intercept(
      { method: 'GET', url: '**/v2/organizations/*/apps' },
      { statusCode: 400, body: { code: 'unexpected_error_occurred' } }
    );
    cy.visit(`${HOST}/organizations/${organizationSlug}/apps`);

    gcy('organization-installed-apps-error').should('be.visible');

    // Registered later, so it wins over the failing stub above.
    cy.intercept({ method: 'GET', url: '**/v2/organizations/*/apps' }, (req) =>
      req.continue()
    );
    gcy('organization-installed-apps-retry').click();

    getItem('pending').should('be.visible');
    gcy('organization-installed-apps-error').should('not.exist');
  });
});
