/// <reference types="cypress" />
import { HOST } from '../../common/constants';
import { passkeysTestData } from '../../common/apiCalls/testData/testData';
import {
  createUser,
  deleteAllEmails,
  deleteUserSql,
  enableEmailVerification,
  getParsedResetPasswordEmail,
  login,
  logout,
  requestPasswordReset,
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
  setVirtualAuthenticatorUserVerified,
  switchToAnotherDevice,
  virtualAuthenticatorCredentials,
} from '../../common/passkeys';
import { E2AddPasskeyDialog } from '../../compounds/userSettings/E2AddPasskeyDialog';
import { E2PasskeysReviewDialog } from '../../compounds/userSettings/E2PasskeysReviewDialog';

const USER = 'passkeys_user';
const TOTP_USER = 'passkeys_totp_user';
const UNVERIFIED_USER = 'passkeys_unverified_user';
const EMAIL_USER = 'passkeys-reset@tolgee.test';
const PASSWORD = 'admin';
const NEW_PASSWORD = 'super_new_password!1';
const DEVICE_NAME = /^Chrome on (macOS|Linux|Windows|ChromeOS)$/;

const addDialog = new E2AddPasskeyDialog();
const reviewDialog = new E2PasskeysReviewDialog();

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

      addDialog.open();
      addDialog.getOtpInput().should('not.exist');
      addDialog.getPasskeyButton().should('not.exist');
      addDialog.confirmWithPassword(PASSWORD);
      addDialog.getStep('create').should('be.visible');
      addDialog.getConfirmedMessage().should('be.visible');
      virtualAuthenticatorCredentials().should('have.length', 0);
      addDialog.create();

      gcy('passkey-item').should('have.length', 1);
      virtualAuthenticatorCredentials().should('have.length', 1);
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

    it('shows a wrong password in the dialog and creates nothing', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();

      addDialog.open();
      addDialog.confirmWithPassword('wrong password');
      addDialog.getConfirmError().should('be.visible');
      addDialog.getStep('confirm').should('be.visible');
      gcy('sensitive-protection-dialog').should('not.exist');
      gcy('notistack-snackbar').should('not.exist');
      virtualAuthenticatorCredentials().should('have.length', 0);

      addDialog.confirmWithPassword(PASSWORD);
      addDialog.create();
      gcy('passkey-item').should('have.length', 1);
    });

    it('asks a TOTP user for the password and the 2FA code', () => {
      passkeysTestData.getTotp().then((otp) => login(TOTP_USER, PASSWORD, otp));
      visitAccountSecurity();

      addDialog.open();
      addDialog.confirmWithPassword(PASSWORD, '000000');
      addDialog.getConfirmError().should('be.visible');
      addDialog.getStep('confirm').should('be.visible');
      virtualAuthenticatorCredentials().should('have.length', 0);

      passkeysTestData.getTotp().then((otp) => {
        addDialog.confirmWithPassword(PASSWORD, otp);
      });
      addDialog.create();
      gcy('passkey-item').should('have.length', 1);
      gcy('mfa-disable-button').should('be.visible');
    });

    it('adds a second passkey after confirming with the first one', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();

      cy.intercept('POST', '**/v2/user/passkeys/authentication-options').as(
        'stepUpOptions'
      );
      addDialog.open();
      cy.wait('@stepUpOptions');
      addDialog.getPasswordInput().should('not.exist');
      addDialog.getPasskeyButton().click();
      addDialog.getStep('create').should('be.visible');

      switchToAnotherDevice();
      addDialog.create();
      gcy('passkey-item').should('have.length', 2);
      virtualAuthenticatorCredentials().should('have.length', 1);
    });

    it('lets a user with a passkey confirm with the password instead', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();

      addDialog.open();
      addDialog.getUsePasswordButton().click();
      addDialog.confirmWithPassword(PASSWORD);
      addDialog.getStep('create').should('be.visible');
      addDialog.getCreateButton().click();
      addDialog.getCreateError().should('be.visible');
      addDialog.getStep('create').should('be.visible');
      gcy('passkey-item').should('have.length', 1);
    });

    it('keeps the create step open when the browser prompt fails', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();

      addDialog.open();
      addDialog.confirmWithPassword(PASSWORD);
      addDialog.getStep('create').should('be.visible');
      setVirtualAuthenticatorUserVerified(false);
      addDialog.getCreateButton().click();
      addDialog.getCreateButton().should('be.enabled');
      addDialog.getStep('create').should('be.visible');
      virtualAuthenticatorCredentials().should('have.length', 0);

      setVirtualAuthenticatorUserVerified(true);
      addDialog.create();
      gcy('passkey-item').should('have.length', 1);
    });

    it('leaves no passkey on the device when the dialog is cancelled', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();

      addDialog.open();
      addDialog.cancel();
      virtualAuthenticatorCredentials().should('have.length', 0);

      addDialog.open();
      addDialog.confirmWithPassword(PASSWORD);
      addDialog.getStep('create').should('be.visible');
      addDialog.cancel();
      gcy('passkey-item').should('not.exist');
      virtualAuthenticatorCredentials().should('have.length', 0);
    });

    describe('after a password change', () => {
      it('asks to review the passkeys and removes one there', () => {
        login(USER, PASSWORD);
        visitAccountSecurity();
        registerPasskey();

        changePassword(PASSWORD, NEW_PASSWORD);
        reviewDialog.getPasskeys().should('have.length', 1);
        reviewDialog.getRenameButton().should('not.exist');

        reviewDialog.deletePasskey();
        reviewDialog.getEmptyMessage().should('be.visible');
        reviewDialog.confirm();
        gcy('passkey-item').should('not.exist');

        logoutAndVisitLogin();
        gcy('login-passkey-button').click();
        gcy('login-passkey-error').should('be.visible');
        cy.location().its('pathname').should('eq', '/login');
      });

      it('keeps the passkeys the user confirms as their own', () => {
        login(USER, PASSWORD);
        visitAccountSecurity();
        registerPasskey();

        changePassword(PASSWORD, NEW_PASSWORD);
        reviewDialog.getPasskeys().should('have.length', 1);
        reviewDialog.confirm();
        gcy('passkey-item').should('have.length', 1);

        cy.reload();
        gcy('passkeys-settings').should('be.visible');
        reviewDialog.assertClosed();
      });

      it('does not ask a user without passkeys', () => {
        login(USER, PASSWORD);
        visitAccountSecurity();

        changePassword(PASSWORD, NEW_PASSWORD);
        gcy('passkeys-settings').should('be.visible');
        reviewDialog.assertClosed();
      });
    });

    describe('after a password reset by an emailed link', () => {
      beforeEach(() => {
        deleteAllEmails();
        createUser(EMAIL_USER, PASSWORD);
      });

      afterEach(() => {
        deleteUserSql(EMAIL_USER);
      });

      it('asks to review the passkeys in any browser the user signs in from', () => {
        login(EMAIL_USER, PASSWORD);
        visitAccountSecurity();
        registerPasskey();

        cy.then(() => logout());
        requestPasswordReset(EMAIL_USER);
        getParsedResetPasswordEmail().then(({ resetLink }) => {
          visitWithoutPasskeyAutofill(resetLink);
        });
        gcy('reset-password-set-password-input').type(NEW_PASSWORD);
        gcy('reset-password-set-submit-button').click();
        gcy('login-button').should('be.visible');

        loginViaForm(EMAIL_USER, NEW_PASSWORD);
        reviewDialog.getPasskeys().should('have.length', 1);

        cy.clearAllLocalStorage();
        cy.clearAllSessionStorage();
        cy.clearAllCookies();
        visitWithoutPasskeyAutofill(HOST + '/login');
        loginViaForm(EMAIL_USER, NEW_PASSWORD);
        reviewDialog.getPasskeys().should('have.length', 1);
        reviewDialog.confirm();

        cy.reload();
        waitForGlobalLoading();
        gcy('global-user-menu-button').should('be.visible');
        reviewDialog.assertClosed();
      });
    });

    describe('with an unverified email', () => {
      beforeEach(() => {
        enableEmailVerification();
      });

      it('keeps the user on account security without the passkeys section', () => {
        cy.intercept('GET', '**/v2/user/passkeys', cy.spy().as('passkeysList'));
        login(UNVERIFIED_USER, PASSWORD);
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
      registerPasskey({ totp: true });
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
      registerPasskey({ totp: true });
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

function visitAccountSecurity() {
  cy.visit(HOST + '/account/security');
  gcy('passkeys-settings').should('be.visible');
}

function registerPasskey({ totp = false } = {}) {
  addDialog.open();
  if (totp) {
    passkeysTestData.getTotp().then((otp) => {
      addDialog.confirmWithPassword(PASSWORD, otp);
    });
  } else {
    addDialog.confirmWithPassword(PASSWORD);
  }
  addDialog.create();
  gcy('passkey-item').should('have.length', 1);
}

function changePassword(currentPassword: string, newPassword: string) {
  gcy('account-security-current-password-input').type(currentPassword);
  gcy('account-security-new-password-input').type(newPassword);
  cy.intercept('PUT', '**/v2/user/password').as('passwordChange');
  gcy('account-security-change-password')
    .findDcy('global-form-save-button')
    .click();
  cy.wait('@passwordChange').its('response.statusCode').should('eq', 200);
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
  if (autofill) {
    cy.visit(HOST + '/login');
  } else {
    visitWithoutPasskeyAutofill(HOST + '/login');
  }
  cy.wait('@loginOptions');
}

function visitWithoutPasskeyAutofill(url: string) {
  cy.visit(url, {
    onBeforeLoad(win) {
      win.PublicKeyCredential.isConditionalMediationAvailable = () =>
        Promise.resolve(false);
    },
  });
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
