import { HOST } from '../common/constants';

export class E2OwnedAppDetail {
  visit(organizationSlug: string, appId: number) {
    cy.visit(`${HOST}/organizations/${organizationSlug}/apps/owned/${appId}`);
    cy.gcy('owned-app-detail').should('be.visible');
    return this;
  }

  openClientSecretRotation() {
    cy.gcy('owned-app-secrets-rotate').click();
    cy.gcy('client-secret-rotation-dialog').should('be.visible');
    return this;
  }

  openWebhookSecretRotation() {
    cy.gcy('owned-app-webhook-secret-rotate').click();
    cy.gcy('webhook-secret-rotation-dialog').should('be.visible');
    return this;
  }
}
