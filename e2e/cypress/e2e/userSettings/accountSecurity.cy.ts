import * as totp from 'totp-generator';
import {
  createUser,
  deleteUserSql,
  getParsedResetPasswordEmail,
  login,
  setUserType,
  userEnableMfa,
} from '../../common/apiCalls/common';
import { HOST } from '../../common/constants';
import { assertMessage } from '../../common/shared';
import { waitForGlobalLoading } from '../../common/loading';

const INITIAL_EMAIL = 'honza@honza.com';
const INITIAL_PASSWORD = 'honzaaaaaaaa';

describe('Account security', () => {
  beforeEach(() => {
    createUser(INITIAL_EMAIL, INITIAL_PASSWORD);
    login(INITIAL_EMAIL, INITIAL_PASSWORD);
    cy.visit(HOST + '/account/security');
  });

  afterEach(() => {
    deleteUserSql(INITIAL_EMAIL);
  });

  it('changes password', () => {
    const superNewPassword = 'super_new_password!1';
    cy.xpath("//*[@name='currentPassword']").clear().type(INITIAL_PASSWORD);
    cy.xpath("//*[@name='password']").clear().type(superNewPassword);
    cy.contains('Save').click();
    assertMessage('updated');

    cy.xpath("//*[@name='currentPassword']").should('not.have.value');
    cy.xpath("//*[@name='password']").should('not.have.value');

    // Ensure we're still logged in
    cy.reload();
    waitForGlobalLoading();
    cy.location().its('pathname').should('not.eq', '/login');

    // Verify password change applied
    login(INITIAL_EMAIL, superNewPassword);
    cy.reload();
    cy.contains('User profile');
  });

  it('enables mfa', { retries: 5 }, () => {
    cy.gcy('mfa-enable-button').click();
    cy.gcy('mfa-enable-dialog-totp-key')
      .invoke('text')
      .then((key) => {
        submitEnableMfa(key);

        assertMessage('enabled');
        cy.gcy('mfa-recovery-codes-dialog').should('be.visible');
        cy.gcy('mfa-enable-dialog').should('not.exist');

        // Ensure we're still logged in
        cy.reload();
        waitForGlobalLoading();
        cy.location().its('pathname').should('not.eq', '/login');
      });
  });

  it('replaces the secret when the setup expired', { retries: 5 }, () => {
    cy.intercept(
      { method: 'PUT', url: '**/v2/user/mfa/totp', times: 1 },
      { statusCode: 400, body: { code: 'totp_setup_expired' } }
    );
    cy.gcy('mfa-enable-button').click();
    cy.gcy('mfa-enable-dialog-totp-key')
      .invoke('text')
      .then((expiredKey) => {
        submitEnableMfa(expiredKey);
        cy.gcy('mfa-enable-dialog-totp-key')
          .should('not.have.text', expiredKey)
          .invoke('text')
          .then((freshKey) => {
            submitEnableMfa(freshKey);
            cy.gcy('mfa-recovery-codes-dialog').should('be.visible');
          });
      });
  });

  it('disables mfa', () => {
    userEnableMfa(INITIAL_EMAIL, [0]);
    cy.reload();

    cy.gcy('mfa-disable-button').click();
    cy.gcy('mfa-disable-dialog')
      .find('[name="password"]')
      .clear()
      .type(INITIAL_PASSWORD);
    cy.gcy('mfa-disable-dialog').findDcy('global-form-save-button').click();

    assertMessage('disabled');
    cy.gcy('mfa-disable-dialog').should('not.exist');

    // Ensure we're still logged in
    cy.reload();
    waitForGlobalLoading();
    cy.location().its('pathname').should('not.eq', '/login');
  });

  it('asks third-party accounts to set a password', () => {
    setUserType(INITIAL_EMAIL, 'THIRD_PARTY');
    cy.reload();

    cy.gcy('account-security-initial-password-set').should('exist');
    cy.xpath("//*[@name='password']").should('not.exist');
    cy.gcy('mfa-enable-button').should('not.exist');
  });

  it('sends an email with reset password instructions', () => {
    setUserType(INITIAL_EMAIL, 'THIRD_PARTY');
    cy.reload();

    cy.gcy('account-security-initial-password-set').click();
    cy.gcy('account-security-set-password-instructions-sent').should('exist');

    getParsedResetPasswordEmail().then((email) => {
      expect(email.toAddress).eq(INITIAL_EMAIL);
    });
  });
});

function submitEnableMfa(key: string) {
  cy.gcy('mfa-enable-dialog')
    .find('[name="otp"]')
    .clear()
    .type(totp(key.replace(/ /g, '')));
  cy.gcy('mfa-enable-dialog')
    .find('[name="password"]')
    .clear()
    .type(INITIAL_PASSWORD);
  cy.gcy('mfa-enable-dialog').findDcy('global-form-save-button').click();
}
