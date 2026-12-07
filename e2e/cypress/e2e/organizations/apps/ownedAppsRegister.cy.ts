import { login } from '../../../common/apiCalls/common';
import { appsTestData } from '../../../common/apiCalls/testData/testData';
import { HOST } from '../../../common/constants';
import { gcy, gcyAdvanced } from '../../../common/shared';
import {
  appManifest,
  getOwnerOrganization,
  hostManifest,
  OWNED_APPS_OWNER,
  registerAppViaApi,
  resetManifestHost,
} from '../../../common/ownedApps';

describe('Owned apps register dialog', () => {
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

  const openRegisterDialog = () => {
    cy.visit(`${HOST}/organizations/${organizationSlug}/apps/owned`);
    gcy('organization-owned-apps-register').click();
    gcy('owned-apps-register-dialog').should('be.visible');
  };

  const submitManifestUrl = (url: string) => {
    gcy('owned-apps-register-manifest-url').find('input').clear().type(url);
    gcy('owned-apps-register-continue').click();
  };

  it('registers an app through url, consent and credentials steps', () => {
    hostManifest('happy', appManifest('happy')).then(({ manifestUrl }) => {
      openRegisterDialog();
      submitManifestUrl(manifestUrl);

      gcy('owned-apps-register-consent').should('be.visible');
      gcyAdvanced({
        value: 'app-chips-item',
        id: 'translations.view',
      }).should('be.visible');
      gcyAdvanced({ value: 'app-chips-item', id: 'keys.view' }).should(
        'be.visible'
      );

      gcy('owned-apps-register-submit').click();

      gcy('owned-apps-register-credentials').should('be.visible');
      gcy('app-credentials-delivered').should('be.visible');
      gcy('app-credentials-client-id').should('be.visible');
      gcy('app-credentials-client-secret').should('be.visible');
      gcy('app-credentials-webhook-secret').should('be.visible');

      gcy('owned-apps-register-credentials-close').click();
      gcy('owned-apps-register-dialog').should('not.exist');
      gcyAdvanced({
        value: 'organization-owned-apps-item',
        'app-id': 'e2e-happy',
      }).should('be.visible');
    });
  });

  it('shows the same-origin error', () => {
    hostManifest(
      'same-origin',
      appManifest('same-origin', { baseUrl: HOST })
    ).then(({ manifestUrl }) => {
      openRegisterDialog();
      submitManifestUrl(manifestUrl);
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
      openRegisterDialog();
      submitManifestUrl(manifestUrl);
      gcyAdvanced({
        value: 'app-register-error',
        code: 'app_manifest_invalid',
      }).should('be.visible');
      gcy('app-register-error-detail').should('have.length', 2);
    });
  });

  it('shows the fetch-failed error', () => {
    openRegisterDialog();
    submitManifestUrl('http://127.0.0.1:1/manifest.json');
    gcyAdvanced({
      value: 'app-register-error',
      code: 'app_manifest_fetch_failed',
    }).should('be.visible');
  });

  it('shows the already-registered error', () => {
    hostManifest('dup', appManifest('dup')).then(({ manifestUrl }) => {
      registerAppViaApi(organizationId, manifestUrl);
      openRegisterDialog();
      submitManifestUrl(manifestUrl);
      gcy('owned-apps-register-consent').should('be.visible');
      gcy('owned-apps-register-submit').click();
      gcyAdvanced({
        value: 'app-register-error',
        code: 'app_already_registered',
      }).should('be.visible');
      gcy('owned-apps-register-consent').should('be.visible');
    });
  });

  it('shows the manifest-changed error and returns to the url step', () => {
    hostManifest('changed', appManifest('changed')).then(({ manifestUrl }) => {
      openRegisterDialog();
      submitManifestUrl(manifestUrl);
      gcy('owned-apps-register-consent').should('be.visible');

      hostManifest(
        'changed',
        appManifest('changed', { version: '1.0.1' })
      ).then(() => {
        gcy('owned-apps-register-submit').click();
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
      openRegisterDialog();
      submitManifestUrl(manifestUrl);
      gcy('owned-apps-register-consent').should('be.visible');
      gcy('owned-apps-register-submit').click();
      gcyAdvanced({
        value: 'app-register-error',
        code: 'some_unexpected_code',
      }).should('be.visible');
    });
  });

  it('back keeps the url, closing resets the dialog state', () => {
    hostManifest('steps', appManifest('steps')).then(({ manifestUrl }) => {
      openRegisterDialog();
      submitManifestUrl(manifestUrl);
      gcy('owned-apps-register-consent').should('be.visible');

      gcy('owned-apps-register-back').click();
      gcy('owned-apps-register-consent').should('not.exist');
      gcy('owned-apps-register-manifest-url')
        .find('input')
        .should('have.value', manifestUrl);

      gcy('owned-apps-register-continue').click();
      gcy('owned-apps-register-consent').should('be.visible');
      cy.get('body').type('{esc}');
      gcy('owned-apps-register-dialog').should('not.exist');

      gcy('organization-owned-apps-register').click();
      gcy('owned-apps-register-manifest-url')
        .find('input')
        .should('have.value', '');
    });
  });

  it('blocks dismissal while a mutation runs', () => {
    hostManifest('guarded', appManifest('guarded')).then(({ manifestUrl }) => {
      cy.intercept('POST', '**/apps/preview', (req) => {
        req.on('response', (res) => {
          res.setDelay(1500);
        });
      });
      openRegisterDialog();
      submitManifestUrl(manifestUrl);
      cy.get('body').type('{esc}');
      gcy('owned-apps-register-dialog').should('be.visible');
      gcy('owned-apps-register-consent').should('be.visible');
    });
  });

  it('blocks dismissal while undelivered credentials are shown', () => {
    hostManifest('undelivered', appManifest('undelivered'), 500).then(
      ({ manifestUrl }) => {
        openRegisterDialog();
        submitManifestUrl(manifestUrl);
        gcy('owned-apps-register-consent').should('be.visible');
        gcy('owned-apps-register-submit').click();

        gcy('owned-apps-register-credentials').should('be.visible');
        gcy('app-credentials-delivery-failed').should('be.visible');

        cy.get('body').type('{esc}');
        gcy('owned-apps-register-dialog').should('be.visible');

        gcy('owned-apps-register-credentials-close').click();
        gcy('owned-apps-register-dialog').should('not.exist');
      }
    );
  });
});
