import { login } from '../../../common/apiCalls/common';
import { appsTestData } from '../../../common/apiCalls/testData/testData';
import { HOST } from '../../../common/constants';
import {
  confirmHardMode,
  confirmStandard,
  gcy,
  gcyAdvanced,
} from '../../../common/shared';
import {
  appManifest,
  getOwnerOrganization,
  hostManifest,
  OWNED_APPS_OWNER,
  registerAppViaApi,
  resetManifestHost,
  rotateSecretViaApi,
} from '../../../common/ownedApps';

describe('Owned app detail', () => {
  let organizationId: number;
  let organizationSlug: string;

  beforeEach(() => {
    appsTestData.clean();
    resetManifestHost();
    appsTestData.generateStandard().then((res) => {
      const organization = getOwnerOrganization(res.body);
      organizationId = organization.id;
      organizationSlug = organization.slug;
    });
    login(OWNED_APPS_OWNER);
  });

  after(() => {
    appsTestData.clean();
    resetManifestHost();
  });

  const registerApp = (key: string, lifecycleStatus = 200) =>
    hostManifest(key, appManifest(key), lifecycleStatus).then(
      ({ manifestUrl }) =>
        registerAppViaApi(organizationId, manifestUrl).then((res) => ({
          appId: res.body.id as number,
          manifestUrl,
        }))
    );

  const visitDetail = (appId: number) => {
    cy.visit(`${HOST}/organizations/${organizationSlug}/apps/owned/${appId}`);
    gcy('owned-app-detail').should('be.visible');
  };

  it('rotates the client secret with a 7 day grace and reports delivery', () => {
    registerApp('rotate-ok').then(({ appId }) => {
      visitDetail(appId);
      cy.intercept('POST', '**/secrets/rotate').as('rotate');

      gcy('owned-app-secrets-rotate').click();
      gcy('client-secret-rotation-dialog').should('be.visible');
      gcy('client-secret-rotation-grace-week').click();
      gcy('client-secret-rotation-rotate').click();

      cy.wait('@rotate').its('request.body.graceSeconds').should('eq', 604800);

      gcyAdvanced({
        value: 'client-secret-rotation-outcome',
        delivered: 'true',
      }).should('be.visible');
      gcy('client-secret-rotation-new')
        .findDcy('app-credentials-client-secret')
        .should('be.visible');

      gcy('client-secret-rotation-close').click();
      gcy('client-secret-rotation-dialog').should('not.exist');
      gcy('owned-app-secrets-item').should('have.length', 2);
    });
  });

  it('rotates the client secret with the default grace when delivery fails', () => {
    registerApp('rotate-grace', 500).then(({ appId }) => {
      visitDetail(appId);
      cy.intercept('POST', '**/secrets/rotate').as('rotate');

      gcy('owned-app-secrets-rotate').click();
      gcy('client-secret-rotation-rotate').click();

      cy.wait('@rotate').its('request.body.graceSeconds').should('eq', 86400);

      gcyAdvanced({
        value: 'client-secret-rotation-outcome',
        delivered: 'false',
      }).should('be.visible');
      gcy('client-secret-rotation-close').click();
    });
  });

  it('warns in the dialog when the live secret cap is reached', () => {
    registerApp('rotate-cap').then(({ appId }) => {
      rotateSecretViaApi(organizationId, appId);
      rotateSecretViaApi(organizationId, appId);
      visitDetail(appId);

      gcy('owned-app-secrets-rotate').click();
      gcy('client-secret-rotation-rotate').click();

      gcy('client-secret-rotation-cap-warning').should('be.visible');
      gcy('notistack-snackbar').should('not.exist');
      gcy('client-secret-rotation-dialog').should('be.visible');
    });
  });

  it('rotates the webhook secret and reports delivery', () => {
    registerApp('webhook-ok').then(({ appId }) => {
      visitDetail(appId);

      gcy('owned-app-webhook-secret-rotate').click();
      gcy('webhook-secret-rotation-dialog').should('be.visible');
      gcy('webhook-secret-rotation-rotate').click();

      gcy('webhook-secret-rotation-new')
        .findDcy('app-credentials-delivered')
        .should('be.visible');
      gcy('webhook-secret-rotation-new')
        .findDcy('app-credentials-webhook-secret')
        .should('be.visible');

      gcy('webhook-secret-rotation-done').click();
      gcy('webhook-secret-rotation-dialog').should('not.exist');
    });
  });

  it('shows the failed delivery outcome on webhook secret rotation and blocks dismissal', () => {
    registerApp('webhook-fail').then(({ appId }) => {
      hostManifest('webhook-fail', appManifest('webhook-fail'), 500);
      visitDetail(appId);

      gcy('owned-app-webhook-secret-rotate').click();
      gcy('webhook-secret-rotation-rotate').click();

      gcy('webhook-secret-rotation-new')
        .findDcy('app-credentials-delivery-failed')
        .should('be.visible');

      cy.get('body').type('{esc}');
      gcy('webhook-secret-rotation-dialog').should('be.visible');

      gcy('webhook-secret-rotation-done').click();
      gcy('webhook-secret-rotation-dialog').should('not.exist');
    });
  });

  it('revokes a secret with force=false and warns when only expiring secrets remain', () => {
    registerApp('revoke').then(({ appId }) => {
      rotateSecretViaApi(organizationId, appId);
      visitDetail(appId);

      gcy('owned-app-secrets-item').should('have.length', 2);
      cy.intercept('DELETE', '**/secrets/*').as('revoke');

      gcyAdvanced({ value: 'owned-app-secrets-item', expiring: 'false' })
        .findDcy('owned-app-secret-revoke')
        .click();

      gcy('owned-app-secret-revoke-only-expiring-warning').should('be.visible');
      confirmStandard();

      cy.wait('@revoke').its('request.url').should('contain', 'force=false');
      gcy('owned-app-secrets-item').should('have.length', 1);
      gcyAdvanced({
        value: 'owned-app-secrets-item',
        expiring: 'true',
      }).should('be.visible');
    });
  });

  it('remove everywhere is gated by the hard-mode confirmation and redirects to the list', () => {
    registerApp('remove').then(({ appId }) => {
      visitDetail(appId);

      gcy('owned-app-remove-everywhere').click();
      gcy('global-confirmation-confirm').should('be.disabled');
      confirmHardMode();

      cy.url().should('match', /\/apps\/owned\/?$/);
      gcy('organization-owned-apps-empty').should('be.visible');
    });
  });
});
