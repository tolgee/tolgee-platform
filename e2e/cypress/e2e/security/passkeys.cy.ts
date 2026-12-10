/// <reference types="cypress" />
import { HOST } from '../../common/constants';
import { passkeysTestData } from '../../common/apiCalls/testData/testData';
import {
  deleteAllEmails,
  disableEmailVerification,
  enableEmailVerification,
  getParsedResetPasswordEmail,
  login,
  logout,
  requestPasswordReset,
} from '../../common/apiCalls/common';
import { getUserListItem } from '../../common/administration';
import { assertSignedIn, loginViaForm } from '../../common/login';
import { confirmHardMode, gcy, gcyAdvanced } from '../../common/shared';
import { waitForGlobalLoading } from '../../common/loading';
import { notifications } from '../../common/notifications';
import {
  addVirtualAuthenticator,
  blockAutomaticPasskeyPrompt,
  holdVirtualAuthenticatorPrompt,
  isVirtualAuthenticatorSupported,
  removeVirtualAuthenticators,
  setVirtualAuthenticatorUserVerified,
  switchToAnotherDevice,
  useNonSuperToken,
  virtualAuthenticatorCredentials,
  visitWithoutPasskeyAutofill,
} from '../../common/passkeys';
import { E2AccountSecurity } from '../../compounds/userSettings/E2AccountSecurity';
import { E2AddPasskeyDialog } from '../../compounds/userSettings/E2AddPasskeyDialog';
import { E2PasskeysReviewDialog } from '../../compounds/userSettings/E2PasskeysReviewDialog';

const USER = 'passkeys_user';

const TOTP_USER = 'passkeys_totp_user';
const UNVERIFIED_USER = 'passkeys_unverified_user';
const ADMIN_USER = 'passkeys_admin_user';
const EMAIL_USER = 'passkeys-reset@tolgee.test';
const EMAIL_USER_NAME = 'Reset';
const PASSWORD = 'admin';
const NEW_PASSWORD = 'super_new_password!1';
const DEVICE_NAME = /^Chrome on (macOS|Linux|Windows|ChromeOS)$/;

const accountSecurity = new E2AccountSecurity();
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
      accountSecurity.visit();
      gcy('mfa-enable-button').should('be.visible');

      addDialog.open();
      addDialog.getOtpInput().should('not.exist');
      addDialog.getOtpHint().should('not.exist');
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

    it('notifies the user, who gets to account security from the notification', () => {
      login(EMAIL_USER, PASSWORD);
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);
      cy.visit(HOST);

      notifications.getNotifications().should('have.length', 1);
      gcy('notifications-passkey-added-user').should(
        'have.text',
        EMAIL_USER_NAME
      );
      notifications.getNotifications().first().click();
      cy.location().its('pathname').should('eq', '/account/security');
    });

    it('renames a passkey', () => {
      login(USER, PASSWORD);
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);
      renamePasskey('Home desktop');
    });

    it('deletes a passkey after confirming its name', () => {
      login(USER, PASSWORD);
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);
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
      accountSecurity.visit();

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
      accountSecurity.visit();

      addDialog.open();
      addDialog.getOtpHint().should('be.visible');
      addDialog.confirmWithPassword(PASSWORD, '000000');
      addDialog.getConfirmError('invalid_otp_code').should('be.visible');
      addDialog.getStep('confirm').should('be.visible');
      virtualAuthenticatorCredentials().should('have.length', 0);

      passkeysTestData.getTotp().then((otp) => {
        addDialog.confirmWithPassword(PASSWORD, otp);
      });
      addDialog.create();
      gcy('passkey-item').should('have.length', 1);
      gcy('mfa-disable-button').should('be.visible');
    });

    it('adds a second passkey with the password, without a passkey option', () => {
      login(USER, PASSWORD);
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);

      cy.intercept(
        'POST',
        '**/v2/user/passkeys/authentication-options',
        cy.spy().as('stepUpOptions')
      );
      addDialog.open();
      addDialog.getPasswordInput().should('be.visible');
      addDialog.getPasskeyButton().should('not.exist');
      addDialog.getUsePasskeyLink().should('not.exist');
      addDialog.confirmWithPassword(PASSWORD);
      addDialog.getStep('create').should('be.visible');

      switchToAnotherDevice();
      addDialog.create();
      gcy('passkey-item').should('have.length', 2);
      virtualAuthenticatorCredentials().should('have.length', 1);
      cy.get('@stepUpOptions').should('not.have.been.called');
    });

    it('reports a passkey that already is on the device', () => {
      login(USER, PASSWORD);
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);

      addDialog.open();
      addDialog.confirmWithPassword(PASSWORD);
      addDialog.getStep('create').should('be.visible');
      addDialog.getConfirmedMessage().should('be.visible');
      addDialog.getCreateButton().click();
      addDialog.getCreateError().should('be.visible');
      addDialog.getConfirmedMessage().should('not.exist');
      addDialog.getCreateButton().should('be.enabled');
      addDialog.getStep('create').should('be.visible');
      gcy('passkey-item').should('have.length', 1);
    });

    it('keeps the create step open when the browser prompt fails', () => {
      login(USER, PASSWORD);
      accountSecurity.visit();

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
      accountSecurity.visit();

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

    describe('while the browser prompt does not answer', () => {
      beforeEach(() => {
        login(USER, PASSWORD);
        accountSecurity.visit();
        addDialog.open();
        addDialog.confirmWithPassword(PASSWORD);
        holdVirtualAuthenticatorPrompt();
        addDialog.startCreating();
      });

      afterEach(() => {
        gcy('passkey-item').should('not.exist');
        virtualAuthenticatorCredentials().should('have.length', 0);
      });

      it('closes the dialog with the cancel button', () => {
        addDialog.cancel();
      });

      it('closes the dialog with a click outside', () => {
        addDialog.clickOutside();
      });

      it('closes the dialog with the escape key', () => {
        addDialog.pressEscape();
      });
    });

    describe('after a password change', () => {
      it('asks to review the passkeys and removes one there', () => {
        login(USER, PASSWORD);
        accountSecurity.visit();
        accountSecurity.registerPasskey(PASSWORD);

        accountSecurity.changePassword(PASSWORD, NEW_PASSWORD);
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
        accountSecurity.visit();
        accountSecurity.registerPasskey(PASSWORD);

        accountSecurity.changePassword(PASSWORD, NEW_PASSWORD);
        reviewDialog.getPasskeys().should('have.length', 1);
        reviewDialog.confirm();
        gcy('passkey-item').should('have.length', 1);

        cy.reload();
        gcy('passkeys-settings').should('be.visible');
        reviewDialog.assertClosed();
      });

      it('offers a retry instead of the confirmation when the passkeys fail to load', () => {
        login(USER, PASSWORD);
        accountSecurity.visit();
        accountSecurity.registerPasskey(PASSWORD);
        accountSecurity.changePassword(PASSWORD, NEW_PASSWORD);
        reviewDialog.getPasskeys().should('have.length', 1);

        let failing = true;
        cy.intercept('GET', '**/v2/user/passkeys', (req) => {
          if (failing) {
            req.reply({
              statusCode: 400,
              body: { code: 'unexpected_error_occurred' },
            });
          }
        });
        cy.reload();
        reviewDialog.getLoadError().should('be.visible');
        reviewDialog.getEmptyMessage().should('not.exist');
        reviewDialog.getConfirmButton().should('not.exist');

        // The page refetches the passkeys on its own, so the failure ends only with the next click,
        // which must be the one on retry.
        cy.document().then((doc) =>
          doc.addEventListener('click', () => (failing = false), {
            capture: true,
            once: true,
          })
        );
        reviewDialog.retry();
        reviewDialog.getPasskeys().should('have.length', 1);
        reviewDialog.confirm();
      });

      it('does not ask a user without passkeys', () => {
        login(USER, PASSWORD);
        accountSecurity.visit();

        accountSecurity.changePassword(PASSWORD, NEW_PASSWORD);
        gcy('passkeys-settings').should('be.visible');
        reviewDialog.assertClosed();
      });
    });

    describe('after a password reset by an emailed link', () => {
      beforeEach(() => {
        deleteAllEmails();
      });

      it('asks to review the passkeys in any browser the user signs in from', () => {
        login(EMAIL_USER, PASSWORD);
        accountSecurity.visit();
        accountSecurity.registerPasskey(PASSWORD);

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

    it('hides the passkeys section in an impersonated session', () => {
      login(ADMIN_USER, PASSWORD);
      cy.visit(`${HOST}/administration/users`);
      getUserListItem(USER)
        .findDcy('administration-user-debug-account')
        .click();
      gcy('administration-debug-customer-account-message').should('be.visible');

      cy.visit(HOST + '/account/security');
      gcy('mfa-enable-button').should('be.visible');
      gcy('passkeys-settings').should('not.exist');
    });

    describe('with an unverified email', () => {
      beforeEach(() => {
        enableEmailVerification();
      });

      afterEach(() => {
        disableEmailVerification();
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
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);

      logoutAndVisitLogin();
      gcy('login-passkey-button').click();
      assertSignedIn();

      cy.visit(`${HOST}/projects/${projectId}/manage/edit/advanced`);
      gcy('project-settings-delete-button').click();
      confirmHardMode();
      assertProjectDeleted();
    });

    it('signs in from the username field autofill', () => {
      login(USER, PASSWORD);
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);

      logoutAndVisitLogin({ autofill: true });
      assertSignedIn();
    });

    it('signs a TOTP user in without asking for a code', () => {
      passkeysTestData.getTotp().then((otp) => login(TOTP_USER, PASSWORD, otp));
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD, passkeysTestData.getTotp);
      gcy('mfa-disable-button').should('be.visible');

      logoutAndVisitLogin();
      gcy('login-passkey-button').click();
      assertSignedIn();
    });

    it('still signs in with the password only', () => {
      login(USER, PASSWORD);
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);

      logoutAndVisitLogin();
      loginViaForm(USER, PASSWORD);
      assertSignedIn();
    });

    it('refuses a disabled account', () => {
      login(USER, PASSWORD);
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);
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
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);

      deleteProjectWithNonSuperToken();
      assertProjectDeleted();
    });

    it('confirms the operation with the passkey button', () => {
      login(USER, PASSWORD);
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);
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
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);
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
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD, passkeysTestData.getTotp);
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

function renamePasskey(name: string) {
  gcy('passkey-item-rename').click();
  gcy('passkey-rename-input').clear().type(name);
  gcy('passkey-rename-dialog').findDcy('global-form-save-button').click();
  gcyAdvanced({ value: 'passkey-item', name }).should('be.visible');
}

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

function assertProjectDeleted() {
  gcy('sensitive-protection-dialog').should('not.exist');
  cy.location().its('pathname').should('not.contain', '/manage/edit/advanced');
}
