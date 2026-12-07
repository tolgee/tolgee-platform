import { HOST } from '../common/constants';

export class E2OwnedAppsRegisterDialog {
  open(organizationSlug: string) {
    cy.visit(`${HOST}/organizations/${organizationSlug}/apps/owned`);
    this.getOpenButton().click();
    this.getDialog().should('be.visible');
    return this;
  }

  getOpenButton() {
    return cy.gcy('organization-owned-apps-register');
  }

  getDialog() {
    return cy.gcy('owned-apps-register-dialog');
  }

  getManifestUrlInput() {
    return cy.gcy('owned-apps-register-manifest-url').find('input');
  }

  submitManifestUrl(url: string) {
    this.getManifestUrlInput().clear().type(url);
    this.continue();
    return this;
  }

  continue() {
    cy.gcy('owned-apps-register-continue').click();
    return this;
  }

  submit() {
    cy.gcy('owned-apps-register-submit').click();
    return this;
  }

  close() {
    cy.gcy('owned-apps-register-credentials-close').click();
    this.getDialog().should('not.exist');
    return this;
  }
}
