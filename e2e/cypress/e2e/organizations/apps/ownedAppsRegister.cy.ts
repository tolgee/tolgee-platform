import { HOST } from '../../../common/constants';
import { gcy, gcyAdvanced } from '../../../common/shared';
import {
  appManifest,
  cleanupOwnedAppsData,
  hostManifest,
  LIFECYCLE_REJECTS_DELIVERY,
  registerAppViaApi,
  setupOwnedAppsData,
  TEST_APP_ID_PREFIX,
} from '../../../common/ownedApps';
import { E2OwnedAppsRegisterDialog } from '../../../compounds/E2OwnedAppsRegisterDialog';

describe('Owned apps register dialog', () => {
  let organizationId: number;
  let organizationSlug: string;

  const dialog = new E2OwnedAppsRegisterDialog();

  beforeEach(() => {
    setupOwnedAppsData().then((organization) => {
      organizationId = organization.id;
      organizationSlug = organization.slug;
    });
  });

  after(() => {
    cleanupOwnedAppsData();
  });

  it('registers an app through url, consent and credentials steps', () => {
    hostManifest('happy', appManifest('happy')).then(({ manifestUrl }) => {
      dialog.open(organizationSlug).submitManifestUrl(manifestUrl);

      gcy('owned-apps-register-consent').should('be.visible');
      gcyAdvanced({
        value: 'app-chips-item',
        id: 'translations.view',
      }).should('be.visible');
      gcyAdvanced({ value: 'app-chips-item', id: 'keys.view' }).should(
        'be.visible'
      );

      dialog.submit();

      gcy('owned-apps-register-credentials').should('be.visible');
      gcy('app-credentials-delivered').should('be.visible');
      gcy('app-credentials-client-id').should('be.visible');
      gcy('app-credentials-client-secret').should('be.visible');
      gcy('app-credentials-webhook-secret').should('be.visible');

      dialog.close();
      gcyAdvanced({
        value: 'organization-owned-apps-item',
        'app-id': `${TEST_APP_ID_PREFIX}happy`,
      }).should('be.visible');
    });
  });

  it('shows the same-origin error', () => {
    hostManifest(
      'same-origin',
      appManifest('same-origin', { baseUrl: HOST })
    ).then(({ manifestUrl }) => {
      dialog.open(organizationSlug).submitManifestUrl(manifestUrl);
      gcyAdvanced({
        value: 'app-register-error',
        code: 'app_manifest_same_origin_as_tolgee',
      }).should('be.visible');
    });
  });

  it('shows the invalid-manifest error with its details list', () => {
    hostManifest(
      'invalid',
      appManifest('invalid', { name: '', scopes: ['not.a.scope'] })
    ).then(({ manifestUrl }) => {
      dialog.open(organizationSlug).submitManifestUrl(manifestUrl);
      gcyAdvanced({
        value: 'app-register-error',
        code: 'app_manifest_invalid',
      }).should('be.visible');
      gcy('app-register-error-detail').should('have.length', 2);
    });
  });

  it('shows the fetch-failed error', () => {
    dialog
      .open(organizationSlug)
      .submitManifestUrl('http://127.0.0.1:1/manifest.json');
    gcyAdvanced({
      value: 'app-register-error',
      code: 'app_manifest_fetch_failed',
    }).should('be.visible');
  });

  it('shows the already-registered error', () => {
    hostManifest('dup', appManifest('dup')).then(({ manifestUrl }) => {
      registerAppViaApi(organizationId, manifestUrl);
      dialog.open(organizationSlug).submitManifestUrl(manifestUrl);
      gcy('owned-apps-register-consent').should('be.visible');
      dialog.submit();
      gcyAdvanced({
        value: 'app-register-error',
        code: 'app_already_registered',
      }).should('be.visible');
      gcy('owned-apps-register-consent').should('be.visible');
    });
  });

  it('shows the manifest-changed error and returns to the url step', () => {
    hostManifest('changed', appManifest('changed')).then(({ manifestUrl }) => {
      dialog.open(organizationSlug).submitManifestUrl(manifestUrl);
      gcy('owned-apps-register-consent').should('be.visible');

      hostManifest(
        'changed',
        appManifest('changed', { version: '1.0.1' })
      ).then(() => {
        dialog.submit();
        gcyAdvanced({
          value: 'app-register-error',
          code: 'app_manifest_changed',
        }).should('be.visible');
        gcy('owned-apps-register-manifest-url').should('be.visible');
        gcy('owned-apps-register-consent').should('not.exist');
      });
    });
  });

  it('shows the generic error for an unknown code', () => {
    hostManifest('generic', appManifest('generic')).then(({ manifestUrl }) => {
      cy.intercept('POST', '**/owned-apps', {
        statusCode: 400,
        body: { code: 'some_unexpected_code', params: [] },
      });
      dialog.open(organizationSlug).submitManifestUrl(manifestUrl);
      gcy('owned-apps-register-consent').should('be.visible');
      dialog.submit();
      gcyAdvanced({
        value: 'app-register-error',
        code: 'some_unexpected_code',
      }).should('be.visible');
    });
  });

  it('back keeps the url, closing resets the dialog state', () => {
    hostManifest('steps', appManifest('steps')).then(({ manifestUrl }) => {
      dialog.open(organizationSlug).submitManifestUrl(manifestUrl);
      gcy('owned-apps-register-consent').should('be.visible');

      gcy('owned-apps-register-back').click();
      gcy('owned-apps-register-consent').should('not.exist');
      dialog.getManifestUrlInput().should('have.value', manifestUrl);

      dialog.continue();
      gcy('owned-apps-register-consent').should('be.visible');
      cy.get('body').type('{esc}');
      dialog.getDialog().should('not.exist');

      dialog.getOpenButton().click();
      dialog.getManifestUrlInput().should('have.value', '');
    });
  });

  it('blocks dismissal while a mutation runs', () => {
    hostManifest('guarded', appManifest('guarded')).then(({ manifestUrl }) => {
      cy.intercept('POST', '**/apps/preview', (req) => {
        req.on('response', (res) => {
          res.setDelay(5000);
        });
      });
      dialog.open(organizationSlug).submitManifestUrl(manifestUrl);
      gcy('owned-apps-register-continue')
        .findDcy('global-loading')
        .should('be.visible');
      cy.get('body').type('{esc}');
      dialog.getDialog().should('be.visible');
      gcy('owned-apps-register-consent').should('be.visible');
    });
  });

  it('blocks dismissal while undelivered credentials are shown', () => {
    hostManifest(
      'undelivered',
      appManifest('undelivered'),
      LIFECYCLE_REJECTS_DELIVERY
    ).then(({ manifestUrl }) => {
      dialog.open(organizationSlug).submitManifestUrl(manifestUrl);
      gcy('owned-apps-register-consent').should('be.visible');
      dialog.submit();

      gcy('owned-apps-register-credentials').should('be.visible');
      gcy('app-credentials-delivery-failed').should('be.visible');

      cy.get('body').type('{esc}');
      dialog.getDialog().should('be.visible');

      dialog.close();
    });
  });
});
