import { HOST } from '../common/constants';

export class E2InstallAppDialog {
  open(organizationSlug: string) {
    cy.visit(`${HOST}/organizations/${organizationSlug}/apps`);
    cy.gcy('organization-installed-apps-install-button').click();
    this.getDialog().should('be.visible');
    return this;
  }

  getDialog() {
    return cy.gcy('app-install-dialog');
  }

  getManifestUrlInput() {
    return cy.gcy('app-install-manifest-url').find('input');
  }

  submitManifestUrl(url: string) {
    this.getManifestUrlInput().clear().type(url);
    cy.gcy('app-install-continue').click();
    return this;
  }

  approveInstall() {
    cy.gcy('app-install-consent').should('be.visible');
    cy.gcy('app-install-submit').click();
    return this;
  }
}
