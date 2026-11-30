/// <reference types="cypress" />
import { HOST } from '../../common/constants';
import { passkeysTestData } from '../../common/apiCalls/testData/testData';
import {
  enableEmailVerification,
  internalFetch,
  login,
  logout,
} from '../../common/apiCalls/common';
import { loginViaForm } from '../../common/login';
import { confirmHardMode, gcy, gcyAdvanced } from '../../common/shared';
import { waitForGlobalLoading } from '../../common/loading';
import { notifications } from '../../common/notifications';
import {
  addVirtualAuthenticator,
  blockAutomaticPasskeyPrompt,
  isVirtualAuthenticatorSupported,
  removeVirtualAuthenticators,
  virtualAuthenticatorCredentials,
} from '../../common/passkeys';

const USER = 'passkeys_user';
const TOTP_USER = 'passkeys_totp_user';
const PASSWORD = 'admin';
const DEVICE_NAME = /^Chrome on (macOS|Linux|Windows|ChromeOS)$/;

describe('Passkeys', () => {
  let projectId: number;

  before(function () {
    if (!isVirtualAuthenticatorSupported()) {
      this.skip();
    }
  });

  beforeEach(() => {
    passkeysTestData.clean();
    passkeysTestData.generateStandard().then((res) => {
      projectId = res.body.projects.find(
        (p) => p.name === 'Passkeys project'
      ).id;
    });
    addVirtualAuthenticator();
  });

  afterEach(() => {
    removeVirtualAuthenticators();
    passkeysTestData.clean();
  });

  describe('account security', () => {
    it('adds a passkey named after the browser and leaves 2FA alone', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      gcy('mfa-enable-button').should('be.visible');

      gcy('passkey-add-button').click();
      gcy('passkey-item').should('have.length', 1);
      gcy('passkey-item-name').invoke('text').should('match', DEVICE_NAME);
      gcy('passkey-rename-dialog').should('not.exist');
      gcy('mfa-recovery-codes-dialog').should('not.exist');
      gcy('mfa-enable-button').should('be.visible');
      gcy('mfa-recovery-button').should('not.exist');
      notifications.getNotifications().should('have.length', 1);

      cy.reload();
      waitForGlobalLoading();
      cy.location().its('pathname').should('not.eq', '/login');
      gcy('passkey-item').should('have.length', 1);
    });

    it('renames a passkey', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();
      renamePasskey('Home desktop');
    });

    it('deletes a passkey after confirming its name', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();
      renamePasskey('Work laptop');

      gcy('passkey-item-delete').click();
      gcy('global-confirmation-dialog')
        .findDcy('passkey-delete-name')
        .should('have.length', 1);
      gcyAdvanced({ value: 'passkey-delete-name', name: 'Work laptop' }).should(
        'be.visible'
      );
      gcy('global-confirmation-confirm').click();

      gcy('passkey-item').should('not.exist');
      gcy('mfa-enable-button').should('be.visible');
    });

    it('confirms the identity before creating the passkey', () => {
      login(USER, PASSWORD);
      useNonSuperToken(USER);
      visitAccountSecurity();

      gcy('passkey-add-button').click();
      gcy('sensitive-protection-dialog').should('be.visible');
      virtualAuthenticatorCredentials().should('have.length', 0);
      gcy('sensitive-dialog-password-input').type(PASSWORD);
      gcy('sensitive-protection-dialog')
        .findDcy('global-form-save-button')
        .click();
      gcy('sensitive-protection-dialog').should('not.exist');
      gcy('passkey-add-error').should('be.visible');
      gcy('passkey-item').should('not.exist');

      gcy('passkey-add-button').click();
      gcy('passkey-item').should('have.length', 1);
      gcy('passkey-add-error').should('not.exist');
      virtualAuthenticatorCredentials().should('have.length', 1);
    });

    it('leaves no passkey on the device when the confirmation is cancelled', () => {
      login(USER, PASSWORD);
      useNonSuperToken(USER);
      visitAccountSecurity();

      gcy('passkey-add-button').click();
      gcy('sensitive-protection-dialog')
        .findDcy('global-form-cancel-button')
        .click();
      gcy('sensitive-protection-dialog').should('not.exist');
      gcy('passkey-add-error').should('not.exist');
      gcy('passkey-item').should('not.exist');
      virtualAuthenticatorCredentials().should('have.length', 0);
    });

    describe('with an unverified email', () => {
      beforeEach(() => {
        enableEmailVerification();
        markEmailUnverified(USER);
      });

      afterEach(() => {
        deleteEmailVerification(USER);
      });

      it('keeps the user on account security without the passkeys section', () => {
        cy.intercept('GET', '**/v2/user/passkeys', cy.spy().as('passkeysList'));
        login(USER, PASSWORD);
        cy.visit(HOST + '/account/security');
        gcy('account-security-provider-connect').should('have.length.gt', 0);
        gcy('passkeys-settings').should('not.exist');
        cy.location().its('pathname').should('eq', '/account/security');
        cy.get('@passkeysList').should('not.have.been.called');
      });
    });
  });

  describe('sign in', () => {
    it('signs in with the passkey button without a password', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();

      logoutAndVisitLogin();
      gcy('login-passkey-button').click();
      assertLoggedIn();

      cy.visit(`${HOST}/projects/${projectId}/manage/edit/advanced`);
      gcy('project-settings-delete-button').click();
      confirmHardMode();
      assertProjectDeleted();
    });

    it('signs in from the username field autofill', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();

      logoutAndVisitLogin({ autofill: true });
      assertLoggedIn();
    });

    it('signs a TOTP user in without asking for a code', () => {
      passkeysTestData.getTotp().then((otp) => login(TOTP_USER, PASSWORD, otp));
      visitAccountSecurity();
      registerPasskey();
      gcy('mfa-disable-button').should('be.visible');

      logoutAndVisitLogin();
      gcy('login-passkey-button').click();
      assertLoggedIn();
    });

    it('still signs in with the password only', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();

      logoutAndVisitLogin();
      loginViaForm(USER, PASSWORD);
      assertLoggedIn();
    });

    it('refuses a disabled account', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();
      passkeysTestData.disableUser(USER);

      logoutAndVisitLogin();
      gcy('login-passkey-button').click();
      gcy('login-passkey-error').should('be.visible');
      gcy('login-button').should('be.visible');
      cy.location().its('pathname').should('eq', '/login');

      loginViaForm(USER, 'wrong password');
      gcy('login-error').should('be.visible');
      gcy('login-passkey-error').should('not.exist');
    });
  });

  describe('sensitive operations', () => {
    it('asks for the passkey right away', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();

      deleteProjectWithNonSuperToken();
      assertProjectDeleted();
    });

    it('confirms the operation with the passkey button', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();
      const prompt = blockAutomaticPasskeyPrompt();

      deleteProjectWithNonSuperToken();
      gcy('sensitive-protection-dialog').should('be.visible');
      prompt.unblock();
      gcy('sensitive-dialog-passkey-button').click();
      gcy('sensitive-dialog-passkey-error').should('be.visible');
      gcy('sensitive-dialog-passkey-button').click();
      assertProjectDeleted();
    });

    it('falls back to the password', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();
      blockAutomaticPasskeyPrompt();

      deleteProjectWithNonSuperToken();
      gcy('sensitive-dialog-use-code').click();
      gcy('sensitive-dialog-password-input').type(PASSWORD);
      gcy('sensitive-protection-dialog')
        .findDcy('global-form-save-button')
        .click();
      assertProjectDeleted();
    });

    it('falls back to the 2FA code for a TOTP user', () => {
      passkeysTestData.getTotp().then((otp) => login(TOTP_USER, PASSWORD, otp));
      visitAccountSecurity();
      registerPasskey();
      blockAutomaticPasskeyPrompt();

      useNonSuperToken(TOTP_USER);
      cy.reload();
      gcy('passkey-item-delete').click();
      gcy('global-confirmation-confirm').click();
      gcy('sensitive-dialog-use-code').click();
      passkeysTestData.getTotp().then((otp) => {
        gcy('sensitive-dialog-otp-input').type(otp);
      });
      gcy('sensitive-protection-dialog')
        .findDcy('global-form-save-button')
        .click();
      gcy('sensitive-protection-dialog').should('not.exist');
      gcy('passkey-item').should('not.exist');
    });
  });

  function deleteProjectWithNonSuperToken() {
    passkeysTestData.getNonSuperToken(USER).then((token) => {
      cy.visit(`${HOST}/projects/${projectId}/manage/edit/advanced`);
      gcy('project-settings-delete-button')
        .click()
        .then(() => {
          window.localStorage.setItem('jwtToken', token);
        });
      confirmHardMode();
    });
  }
});

function useNonSuperToken(username: string) {
  passkeysTestData.getNonSuperToken(username).then((token) => {
    window.localStorage.setItem('jwtToken', token);
  });
}

function markEmailUnverified(username: string) {
  internalFetch('sql/execute', {
    method: 'POST',
    body: `insert into email_verification (code, user_account_id, created_at, updated_at)
           select 'e2e', id, now(), now() from user_account where username = '${username}'`,
  });
}

function deleteEmailVerification(username: string) {
  internalFetch('sql/execute', {
    method: 'POST',
    body: `delete from email_verification
           where user_account_id in (select id from user_account where username = '${username}')`,
  });
}

function visitAccountSecurity() {
  cy.intercept('POST', '**/v2/user/passkeys/registration-options').as(
    'registrationOptions'
  );
  cy.visit(HOST + '/account/security');
  gcy('passkeys-settings').should('be.visible');
  cy.wait('@registrationOptions');
}

function registerPasskey() {
  gcy('passkey-add-button').click();
  gcy('passkey-item').should('have.length', 1);
}

function renamePasskey(name: string) {
  gcy('passkey-item-rename').click();
  gcy('passkey-rename-input').clear().type(name);
  gcy('passkey-rename-dialog').findDcy('global-form-save-button').click();
  gcyAdvanced({ value: 'passkey-item', name }).should('be.visible');
}

/**
 * The virtual authenticator answers the username field's autofill request right away, so it is turned off unless
 * the test is about it.
 */
function logoutAndVisitLogin({ autofill = false } = {}) {
  cy.then(() => logout());
  cy.intercept('POST', '**/api/public/passkey/authentication-options').as(
    'loginOptions'
  );
  cy.visit(HOST + '/login', {
    onBeforeLoad(win) {
      if (!autofill) {
        win.PublicKeyCredential.isConditionalMediationAvailable = () =>
          Promise.resolve(false);
      }
    },
  });
  cy.wait('@loginOptions');
}

function assertProjectDeleted() {
  gcy('sensitive-protection-dialog').should('not.exist');
  cy.location().its('pathname').should('not.contain', '/manage/edit/advanced');
}

function assertLoggedIn() {
  waitForGlobalLoading();
  gcy('login-button').should('not.exist');
  gcy('global-user-menu-button').should('be.visible');
}
