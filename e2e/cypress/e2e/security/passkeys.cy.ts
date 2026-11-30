/// <reference types="cypress" />
import { HOST } from '../../common/constants';
import { passkeysTestData } from '../../common/apiCalls/testData/testData';
import { login, logout } from '../../common/apiCalls/common';
import { loginViaForm } from '../../common/login';
import { confirmHardMode, gcy, gcyAdvanced } from '../../common/shared';
import { waitForGlobalLoading } from '../../common/loading';
import {
  addVirtualAuthenticator,
  blockAutomaticPasskeyPrompt,
  isVirtualAuthenticatorSupported,
  removeVirtualAuthenticators,
} from '../../common/passkeys';

const USER = 'passkeys_user';
const TOTP_USER = 'passkeys_totp_user';
const PASSWORD = 'admin';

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
    it('registers the first passkey and shows recovery codes', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      gcy('mfa-enable-button').should('be.visible');

      gcy('passkey-add-button').click();
      gcy('mfa-recovery-codes-dialog')
        .findDcy('mfa-recovery-code')
        .should('have.length', 10);
      gcy('mfa-recovery-codes-dialog-close').click();

      gcy('passkey-rename-dialog').should('be.visible');
      gcy('passkey-rename-input').clear().type('Work laptop');
      gcy('passkey-rename-dialog').findDcy('global-form-save-button').click();
      gcy('passkey-rename-dialog').should('not.exist');

      gcyAdvanced({ value: 'passkey-item', name: 'Work laptop' }).should(
        'be.visible'
      );
      gcy('mfa-methods-info').should('be.visible');
      gcy('mfa-recovery-button').should('be.visible');
      gcy('mfa-disable-button').should('not.exist');

      cy.reload();
      waitForGlobalLoading();
      cy.location().its('pathname').should('not.eq', '/login');
      gcyAdvanced({ value: 'passkey-item', name: 'Work laptop' }).should(
        'be.visible'
      );
    });

    it('renames a passkey', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();

      gcy('passkey-item-rename').click();
      gcy('passkey-rename-input').clear().type('Home desktop');
      gcy('passkey-rename-dialog').findDcy('global-form-save-button').click();
      gcyAdvanced({ value: 'passkey-item', name: 'Home desktop' }).should(
        'be.visible'
      );
    });

    it('deletes the last passkey and turns two-factor off', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();

      gcy('passkey-item-delete').click();
      gcy('global-confirmation-confirm').click();

      gcy('passkey-item').should('not.exist');
      gcy('mfa-recovery-button').should('not.exist');
      gcy('mfa-enable-button').should('be.visible');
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
      gcy('sensitive-dialog-passkey-error').should('not.exist');
      prompt.unblock();
      gcy('sensitive-dialog-passkey-button').click();
      assertProjectDeleted();
    });

    it('falls back to a recovery code', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey().then((recoveryCode) => {
        blockAutomaticPasskeyPrompt();
        deleteProjectWithNonSuperToken();
        gcy('sensitive-dialog-use-code').click();
        gcy('sensitive-dialog-otp-input').type(recoveryCode);
        gcy('sensitive-protection-dialog')
          .findDcy('global-form-save-button')
          .click();
        assertProjectDeleted();
      });
    });
  });

  describe('login', () => {
    it('asks for the passkey right after the password', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();

      logoutAndVisitLogin();
      loginViaForm(USER, PASSWORD);
      assertLoggedIn();
    });

    it('signs in with the passkey button', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey();
      const prompt = blockAutomaticPasskeyPrompt();

      logoutAndVisitLogin();
      loginViaForm(USER, PASSWORD);
      gcy('login-passkey-button').should('be.visible');
      gcy('login-passkey-error').should('not.exist');
      prompt.unblock();
      gcy('login-passkey-button').click();
      assertLoggedIn();
    });

    it('signs in with a recovery code instead of the passkey', () => {
      login(USER, PASSWORD);
      visitAccountSecurity();
      registerPasskey().then((recoveryCode) => {
        blockAutomaticPasskeyPrompt();
        logoutAndVisitLogin();
        loginViaForm(USER, PASSWORD);
        gcy('login-use-code').click();
        gcy('login-otp-input').type(recoveryCode);
        gcy('login-button').click();
        assertLoggedIn();
      });
    });

    it('lets a TOTP user add a passkey and sign in with either', () => {
      passkeysTestData.getTotp().then((otp) => login(TOTP_USER, PASSWORD, otp));
      visitAccountSecurity();
      gcy('passkey-add-button').click();
      gcy('passkey-rename-dialog').should('be.visible');
      gcy('mfa-recovery-codes-dialog').should('not.exist');
      gcy('passkey-rename-dialog').findDcy('global-form-cancel-button').click();
      gcy('passkey-item').should('have.length', 1);
      gcy('mfa-methods-info').should('be.visible');
      gcy('mfa-disable-button').should('be.visible');
      const prompt = blockAutomaticPasskeyPrompt();

      logoutAndVisitLogin();
      loginViaForm(TOTP_USER, PASSWORD);
      gcy('login-passkey-button').should('be.visible');
      prompt.unblock();
      gcy('login-passkey-button').click();
      assertLoggedIn();

      blockAutomaticPasskeyPrompt();
      logoutAndVisitLogin();
      loginViaForm(TOTP_USER, PASSWORD);
      gcy('login-use-code').click();
      passkeysTestData.getTotp().then((otp) => {
        gcy('login-otp-input').type(otp);
      });
      gcy('login-button').click();
      assertLoggedIn();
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

function visitAccountSecurity() {
  cy.visit(HOST + '/account/security');
  gcy('passkeys-settings').should('be.visible');
}

function registerPasskey() {
  gcy('passkey-add-button').click();
  return gcy('mfa-recovery-codes-dialog')
    .findDcy('mfa-recovery-code')
    .first()
    .invoke('text')
    .then((recoveryCode: string) => {
      gcy('mfa-recovery-codes-dialog-close').click();
      gcy('passkey-rename-dialog').findDcy('global-form-cancel-button').click();
      gcy('passkey-item').should('have.length', 1);
      return cy.wrap(recoveryCode);
    });
}

function logoutAndVisitLogin() {
  cy.then(() => logout());
  cy.visit(HOST + '/login');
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
