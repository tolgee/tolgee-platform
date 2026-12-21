import { HOST } from '../../common/constants';
import { gcy, gcyAdvanced } from '../../common/shared';
import { E2AddPasskeyDialog } from './E2AddPasskeyDialog';

export class E2AccountSecurity {
  private addPasskeyDialog = new E2AddPasskeyDialog();

  visit() {
    cy.visit(HOST + '/account/security');
    gcy('passkeys-settings').should('be.visible');
  }

  visitSessions() {
    cy.visit(HOST + '/account/security');
    gcy('session-list-item').should('exist');
  }

  getSessionRow(ip: string) {
    return gcyAdvanced({ value: 'session-list-item', 'session-ip': ip });
  }

  getConnectedAppRow(clientId: string) {
    return gcyAdvanced({
      value: 'connected-app-list-item',
      'client-id': clientId,
    });
  }

  registerPasskey(password: string, getOtp?: () => Cypress.Chainable<string>) {
    this.addPasskeyDialog.open();
    if (getOtp) {
      getOtp().then((otp) => {
        this.addPasskeyDialog.confirmWithPassword(password, otp);
      });
    } else {
      this.addPasskeyDialog.confirmWithPassword(password);
    }
    this.addPasskeyDialog.create();
    gcy('passkey-item').should('have.length', 1);
  }

  changePassword(currentPassword: string, newPassword: string) {
    gcy('account-security-current-password-input').type(currentPassword);
    gcy('account-security-new-password-input').type(newPassword);
    cy.intercept('PUT', '**/v2/user/password').as('passwordChange');
    gcy('account-security-change-password')
      .findDcy('global-form-save-button')
      .click();
    cy.wait('@passwordChange').its('response.statusCode').should('eq', 200);
  }
}
