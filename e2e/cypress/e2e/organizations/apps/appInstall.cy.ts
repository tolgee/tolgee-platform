import { v2apiFetch } from '../../../common/apiCalls/common';
import { appsInstallFlowTestData } from '../../../common/apiCalls/testData/testData';
import { gcy, gcyAdvanced } from '../../../common/shared';
import {
  appManifest,
  cleanupOwnedAppsData,
  hostManifest,
  setupOwnedAppsData,
  LIFECYCLE_REJECTS_DELIVERY,
  TEST_APP_ID_PREFIX,
} from '../../../common/ownedApps';
import { E2InstallAppDialog } from '../../../compounds/E2InstallAppDialog';

describe('App install dialog', () => {
  let organizationId: number;
  let organizationSlug: string;

  const dialog = new E2InstallAppDialog();

  beforeEach(() => {
    setupOwnedAppsData(appsInstallFlowTestData).then((organization) => {
      organizationId = organization.id;
      organizationSlug = organization.slug;
    });
  });

  after(() => {
    cleanupOwnedAppsData(appsInstallFlowTestData);
  });

  const getInstalledItem = (key: string) =>
    gcyAdvanced({
      value: 'organization-installed-apps-item',
      'app-id': `${TEST_APP_ID_PREFIX}${key}`,
    });

  it('installs a registered app after consent', () => {
    hostManifest('installme', appManifest('installme')).then((hosted) => {
      dialog.open(organizationSlug);
      dialog.submitManifestUrl(hosted.manifestUrl);

      gcy('app-install-consent-scope')
        .findDcyAdvanced({ value: 'app-chips-item', id: 'translations.view' })
        .should('be.visible');
      gcy('app-install-consent-scope')
        .findDcyAdvanced({ value: 'app-chips-item', id: 'keys.view' })
        .should('be.visible');

      dialog.approveInstall();
      dialog.getDialog().should('not.exist');
      getInstalledItem('installme').should('be.visible');
    });
  });

  it('rejects installing an already installed app', () => {
    hostManifest('installed', appManifest('installed')).then((hosted) => {
      dialog.open(organizationSlug);
      dialog.submitManifestUrl(hosted.manifestUrl);
      dialog.approveInstall();

      gcyAdvanced({
        value: 'app-register-error',
        code: 'app_already_installed',
      }).should('be.visible');
      dialog.getDialog().should('be.visible');
    });
  });

  it('offers registering an unknown app and shows the undelivered credentials', () => {
    hostManifest(
      'newapp',
      appManifest('newapp'),
      LIFECYCLE_REJECTS_DELIVERY
    ).then((hosted) => {
      dialog.open(organizationSlug);
      dialog.submitManifestUrl(hosted.manifestUrl);
      dialog.approveInstall();

      gcy('app-install-not-registered').should('be.visible');
      gcy('app-install-not-registered-register').click();

      gcy('app-install-registered-credentials').should('be.visible');
      gcy('app-install-registered-credentials')
        .findDcy('app-credentials-delivery-failed')
        .should('be.visible');
      gcy('app-install-registered-credentials')
        .findDcy('app-credentials-client-secret')
        .should('be.visible');

      cy.get('body').type('{esc}');
      dialog.getDialog().should('be.visible');

      gcy('app-install-registered-credentials-close').click();
      dialog.getDialog().should('not.exist');
      getInstalledItem('newapp').should('be.visible');
    });
  });

  it('cancels the not-registered step without registering', () => {
    hostManifest('newapp', appManifest('newapp')).then((hosted) => {
      dialog.open(organizationSlug);
      dialog.submitManifestUrl(hosted.manifestUrl);
      dialog.approveInstall();

      gcy('app-install-not-registered').should('be.visible');
      gcy('app-install-not-registered-cancel').click();

      dialog.getDialog().should('not.exist');
      getInstalledItem('newapp').should('not.exist');
      assertNotRegistered('newapp');
    });
  });

  const assertNotRegistered = (key: string) =>
    v2apiFetch(`organizations/${organizationId}/owned-apps`).then((res) => {
      const apps: { appId: string }[] = res.body?._embedded?.ownedApps ?? [];
      expect(apps.map((a) => a.appId)).to.not.include(
        `${TEST_APP_ID_PREFIX}${key}`
      );
    });
});
