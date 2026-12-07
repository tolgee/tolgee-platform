import { appsDetailTestData } from '../../../common/apiCalls/testData/testData';
import {
  confirmHardMode,
  confirmStandard,
  gcy,
  gcyAdvanced,
} from '../../../common/shared';
import {
  appManifest,
  cleanupOwnedAppsData,
  findSeededAppId,
  hostManifest,
  rejectLifecycleDeliveries,
  setupOwnedAppsData,
  LIFECYCLE_REJECTS_DELIVERY,
  MAX_LIVE_SECRETS,
} from '../../../common/ownedApps';
import { E2OwnedAppDetail } from '../../../compounds/E2OwnedAppDetail';

describe('Owned app detail', () => {
  let organizationId: number;
  let organizationSlug: string;

  const detail = new E2OwnedAppDetail();

  beforeEach(() => {
    setupOwnedAppsData(appsDetailTestData).then((organization) => {
      organizationId = organization.id;
      organizationSlug = organization.slug;
    });
  });

  after(() => {
    cleanupOwnedAppsData(appsDetailTestData);
  });

  const prepareApp = (key: string, lifecycleStatus = 200) =>
    hostManifest(key, appManifest(key), lifecycleStatus).then(() =>
      findSeededAppId(organizationId, key)
    );

  const assertDisclosureBannerSuppressed = () => {
    gcy('client-secret-rotation-new').should('be.visible');
    gcy('client-secret-rotation-new')
      .findDcy('app-credentials-delivered')
      .should('not.exist');
    gcy('client-secret-rotation-new')
      .findDcy('app-credentials-delivery-failed')
      .should('not.exist');
  };

  it('rotates the client secret with a 7 day grace and reports delivery', () => {
    prepareApp('rotate-ok').then((appId) => {
      detail.visit(organizationSlug, appId);
      cy.intercept('POST', '**/secrets/rotate').as('rotate');

      detail.openClientSecretRotation();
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
      assertDisclosureBannerSuppressed();

      gcy('client-secret-rotation-close').click();
      gcy('client-secret-rotation-dialog').should('not.exist');
      gcy('owned-app-secrets-item').should('have.length', 2);
    });
  });

  it('rotates the client secret with the default grace when delivery fails', () => {
    prepareApp('rotate-grace', LIFECYCLE_REJECTS_DELIVERY).then((appId) => {
      detail.visit(organizationSlug, appId);
      cy.intercept('POST', '**/secrets/rotate').as('rotate');

      detail.openClientSecretRotation();
      gcy('client-secret-rotation-rotate').click();

      cy.wait('@rotate').its('request.body.graceSeconds').should('eq', 86400);

      gcyAdvanced({
        value: 'client-secret-rotation-outcome',
        delivered: 'false',
      }).should('be.visible');
      gcy('client-secret-rotation-new')
        .findDcy('app-credentials-client-secret')
        .should('be.visible');
      assertDisclosureBannerSuppressed();

      cy.get('body').type('{esc}');
      gcy('client-secret-rotation-dialog').should('be.visible');

      gcy('client-secret-rotation-close').click();
      gcy('client-secret-rotation-dialog').should('not.exist');
    });
  });

  it('warns in the dialog when the live secret cap is reached', () => {
    prepareApp('rotate-cap').then((appId) => {
      detail.visit(organizationSlug, appId);
      gcy('owned-app-secrets-item').should('have.length', MAX_LIVE_SECRETS);

      detail.openClientSecretRotation();
      gcy('client-secret-rotation-rotate').click();

      gcy('client-secret-rotation-cap-warning').should('be.visible');
      gcy('notistack-snackbar').should('not.exist');
      gcy('client-secret-rotation-dialog').should('be.visible');
    });
  });

  it('rotates the webhook secret and reports delivery', () => {
    prepareApp('webhook-ok').then((appId) => {
      detail.visit(organizationSlug, appId);

      detail.openWebhookSecretRotation();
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
    prepareApp('webhook-fail').then((appId) => {
      rejectLifecycleDeliveries('webhook-fail');
      detail.visit(organizationSlug, appId);

      detail.openWebhookSecretRotation();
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
    prepareApp('revoke').then((appId) => {
      detail.visit(organizationSlug, appId);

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
    prepareApp('remove').then((appId) => {
      detail.visit(organizationSlug, appId);

      gcy('owned-app-remove-everywhere').click();
      gcy('global-confirmation-confirm').should('be.disabled');
      confirmHardMode();

      cy.url().should('match', /\/apps\/owned\/?$/);
      gcy('organization-owned-apps-item').should('exist');
      gcyAdvanced({
        value: 'organization-owned-apps-item',
        'app-id': 'e2e-remove',
      }).should('not.exist');
    });
  });
});
