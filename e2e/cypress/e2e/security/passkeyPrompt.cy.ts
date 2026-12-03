/// <reference types="cypress" />
import { API_URL, HOST } from '../../common/constants';
import {
  authProviderChange,
  passkeysTestData,
} from '../../common/apiCalls/testData/testData';
import {
  deleteUserSql,
  disableEmailVerification,
  disableOrganizationsSsoProvider,
  enableEmailVerification,
  enableOrganizationsSsoProvider,
  forceDate,
  login,
  logout,
  releaseForcedDate,
  setRecaptchaSecretKey,
} from '../../common/apiCalls/common';
import { loginViaForm } from '../../common/login';
import { gcy } from '../../common/shared';
import { getInput } from '../../common/xPath';
import { waitForGlobalLoading } from '../../common/loading';
import {
  addVirtualAuthenticator,
  blockAutomaticPasskeyPrompt,
  isVirtualAuthenticatorSupported,
  removeVirtualAuthenticators,
  useNonSuperToken,
  virtualAuthenticatorCredentials,
  visitWithoutPasskeyAutofill,
} from '../../common/passkeys';
import { E2AddPasskeyDialog } from '../../compounds/userSettings/E2AddPasskeyDialog';
import { E2PasskeyPrompt } from '../../compounds/userSettings/E2PasskeyPrompt';
import { E2PasskeysReviewDialog } from '../../compounds/userSettings/E2PasskeysReviewDialog';

const PROMPT_USER = 'passkeys_prompt_user';
const PROMPT_TOTP_USER = 'passkeys_prompt_totp_user';
const YOUNG_USER = 'passkeys_user';
const UNVERIFIED_USER = 'passkeys_unverified_user';
const ADMIN_USER = 'passkeys_admin_user';
const FORCED_SSO_USER = 'userNoProviderForcedSsoOrganization@org-forced.com';
const SIGNED_UP_USER = 'passkey-prompt-quick-start@test.com';
const SIGNED_UP_PASSWORD = 'very.strong.password';
const PASSWORD = 'admin';
const NEW_PASSWORD = 'super_new_password!1';
const DAY_MS = 24 * 60 * 60 * 1000;

const prompt = new E2PasskeyPrompt();
const addDialog = new E2AddPasskeyDialog();
const reviewDialog = new E2PasskeysReviewDialog();

describe('Passkey prompt', () => {
  before(function () {
    if (!isVirtualAuthenticatorSupported()) {
      this.skip();
    }
  });

  beforeEach(() => {
    releaseForcedDate();
    passkeysTestData.clean();
    passkeysTestData.generateStandard();
    addVirtualAuthenticator();
  });

  afterEach(() => {
    releaseForcedDate();
    removeVirtualAuthenticators();
    passkeysTestData.clean();
  });

  describe('after a password sign-in', () => {
    it('offers to add a passkey', () => {
      signIn(PROMPT_USER);
      prompt.assertShown('SIGN_IN');
    });

    it('offers to add a passkey after a sign-in with a 2FA code', () => {
      signInWithTotp(PROMPT_TOTP_USER);
      prompt.assertShown('SIGN_IN');
    });

    it('stays away after "Not now" until 90 days pass', () => {
      signIn(PROMPT_USER);
      prompt.assertShown('SIGN_IN');
      prompt.notNow();

      cy.reload();
      assertSignedIn();
      prompt.assertNotShown();

      signIn(PROMPT_USER);
      prompt.assertNotShown();

      moveTimeForwardByDays(89);
      signIn(PROMPT_USER);
      prompt.assertNotShown();

      moveTimeForwardByDays(91);
      signIn(PROMPT_USER);
      prompt.assertShown('SIGN_IN');
    });

    it('takes closing the dialog as "Not now"', () => {
      signIn(PROMPT_USER);
      prompt.assertShown('SIGN_IN');
      prompt.closeWithEscape();

      signIn(PROMPT_USER);
      prompt.assertNotShown();
    });

    it('adds a passkey in the two-step dialog and never comes back', () => {
      signIn(PROMPT_USER);
      prompt.assertShown('SIGN_IN');
      prompt.addPasskey();

      addDialog.getStep('confirm').should('be.visible');
      addDialog.confirmWithPassword(PASSWORD);
      addDialog.create();
      virtualAuthenticatorCredentials().should('have.length', 1);
      cy.visit(HOST + '/account/security');
      gcy('passkey-item').should('have.length', 1);

      signIn(PROMPT_USER);
      prompt.assertNotShown();

      moveTimeForwardByDays(91);
      signIn(PROMPT_USER);
      prompt.assertNotShown();
    });

    it('takes leaving the add passkey dialog as "Not now"', () => {
      signIn(PROMPT_USER);
      prompt.addPasskey();
      addDialog.getStep('confirm').should('be.visible');
      prompt.expectSkip(() => addDialog.cancel());
      virtualAuthenticatorCredentials().should('have.length', 0);

      signIn(PROMPT_USER);
      prompt.assertNotShown();
    });
  });

  describe('after a passkey sign-in', () => {
    it('does not offer anything', () => {
      login(PROMPT_USER, PASSWORD);
      registerPasskey();

      cy.then(() => logout());
      cy.intercept('POST', '**/api/public/passkey/authentication-options').as(
        'loginOptions'
      );
      visitWithoutPasskeyAutofill(HOST + '/login');
      cy.wait('@loginOptions');
      gcy('login-passkey-button').click();
      assertSignedIn();
      prompt.assertNotShown();
    });
  });

  describe('after confirming a sensitive operation', () => {
    it('offers to add a passkey, independently of the sign-in prompt', () => {
      login(PROMPT_USER, PASSWORD);
      createTokenWithNonSuperToken(PROMPT_USER, 'First token');
      confirmWithPassword();
      assertTokenCreated('First token');
      prompt.assertShown('STEP_UP');
      prompt.notNow();

      createTokenWithNonSuperToken(PROMPT_USER, 'Second token');
      confirmWithPassword();
      assertTokenCreated('Second token');
      prompt.assertNotShown();

      signIn(PROMPT_USER);
      prompt.assertShown('SIGN_IN');
    });

    it('offers to add a passkey after a 2FA code', () => {
      passkeysTestData
        .getTotp()
        .then((otp) => login(PROMPT_TOTP_USER, PASSWORD, otp));
      createTokenWithNonSuperToken(PROMPT_TOTP_USER, 'Totp token');
      passkeysTestData.getTotp().then((otp) => {
        gcy('sensitive-dialog-otp-input').type(otp);
      });
      submitSensitiveDialog();
      assertTokenCreated('Totp token');
      prompt.assertShown('STEP_UP');
    });

    it('comes back 90 days after "Not now"', () => {
      login(PROMPT_USER, PASSWORD);
      createTokenWithNonSuperToken(PROMPT_USER, 'First token');
      confirmWithPassword();
      prompt.assertShown('STEP_UP');
      prompt.notNow();

      moveTimeForwardByDays(91);
      login(PROMPT_USER, PASSWORD);
      createTokenWithNonSuperToken(PROMPT_USER, 'Second token');
      confirmWithPassword();
      assertTokenCreated('Second token');
      prompt.assertShown('STEP_UP');
    });

    it('stays away in the session where the sign-in prompt was shown', () => {
      signIn(PROMPT_USER);
      prompt.assertShown('SIGN_IN');
      prompt.notNow();

      createTokenWithNonSuperToken(PROMPT_USER, 'Token');
      confirmWithPassword();
      assertTokenCreated('Token');
      prompt.assertNotShown();
    });

    it('stays away when the confirmation is cancelled', () => {
      login(PROMPT_USER, PASSWORD);
      createTokenWithNonSuperToken(PROMPT_USER, 'Token');
      gcy('sensitive-protection-dialog')
        .findDcy('global-form-cancel-button')
        .click();
      gcy('sensitive-protection-dialog').should('not.exist');
      prompt.assertNotShown();
    });
  });

  describe('stays away', () => {
    it('from an account younger than 7 days', () => {
      signIn(YOUNG_USER);
      prompt.assertNotShown();

      moveTimeForwardByDays(8);
      signIn(YOUNG_USER);
      prompt.assertShown('SIGN_IN');
    });

    it('from a user who has a passkey', () => {
      login(PROMPT_USER, PASSWORD);
      registerPasskey();

      signIn(PROMPT_USER);
      prompt.assertNotShown();

      blockAutomaticPasskeyPrompt();
      createTokenWithNonSuperToken(PROMPT_USER, 'Token');
      gcy('sensitive-dialog-use-code').click();
      confirmWithPassword();
      assertTokenCreated('Token');
      prompt.assertNotShown();
    });

    it('while the passkey review is due', () => {
      login(PROMPT_USER, PASSWORD);
      registerPasskey();
      changePassword(PASSWORD, NEW_PASSWORD);
      reviewDialog.getPasskeys().should('have.length', 1);

      signIn(PROMPT_USER, NEW_PASSWORD);
      reviewDialog.getPasskeys().should('have.length', 1);
      prompt.assertNotShown();
    });

    describe('with an unverified email', () => {
      beforeEach(() => {
        enableEmailVerification();
      });

      afterEach(() => {
        disableEmailVerification();
      });

      it('does not offer anything', () => {
        moveTimeForwardByDays(8);
        visitWithoutPasskeyAutofill(HOST + '/login');
        loginViaForm(UNVERIFIED_USER, PASSWORD);
        gcy('login-button').should('not.exist');
        prompt.assertNotShown();
      });
    });

    describe('during a forced SSO migration', () => {
      beforeEach(() => {
        authProviderChange.clean();
        authProviderChange.generate();
        enableOrganizationsSsoProvider();
      });

      afterEach(() => {
        disableOrganizationsSsoProvider();
        authProviderChange.clean();
      });

      it('does not offer anything', () => {
        moveTimeForwardByDays(8);
        visitWithoutPasskeyAutofill(HOST + '/login');
        loginViaForm(FORCED_SSO_USER, PASSWORD);
        gcy('sso-migration-info-text').should('be.visible');
        prompt.assertNotShown();
      });
    });

    it('in an impersonated session', () => {
      login(ADMIN_USER, PASSWORD);
      cy.visit(`${HOST}/administration/users`);
      cy.contains(PROMPT_USER)
        .closestDcy('administration-users-list-item')
        .findDcy('administration-user-debug-account')
        .click();
      gcy('administration-debug-customer-account-message').should('be.visible');

      createTokenWithNonSuperToken(PROMPT_USER, 'Token');
      confirmWithPassword();
      assertTokenCreated('Token');
      prompt.assertNotShown();
    });

    describe('while the quick start guide is open', () => {
      beforeEach(() => {
        deleteUserSql(SIGNED_UP_USER);
        setRecaptchaSecretKey('dummy_secret_key');
        disableEmailVerification();
      });

      afterEach(() => {
        deleteUserSql(SIGNED_UP_USER);
      });

      it('waits for the guide to be closed', () => {
        signUp(SIGNED_UP_USER, SIGNED_UP_PASSWORD);

        moveTimeForwardByDays(8);
        signIn(SIGNED_UP_USER, SIGNED_UP_PASSWORD);
        gcy('quick-start-dialog').should('be.visible');
        prompt.assertNotShown();

        cy.intercept('PUT', '**/v2/quick-start/set-open/**').as('guideClosed');
        gcy('quick-start-close').click();
        cy.wait('@guideClosed').its('response.statusCode').should('eq', 200);

        signIn(SIGNED_UP_USER, SIGNED_UP_PASSWORD);
        prompt.assertShown('SIGN_IN');
      });
    });

    it('while the onboarding survey is active', () => {
      // The survey itself lives in billing, so the server state that starts it is stubbed here.
      cy.intercept('GET', '**/v2/public/initial-data', (req) => {
        req.continue((res) => {
          if (res.body.userInfo) {
            res.body.onboardingSurveyVersion = 'default_v1';
          }
        });
      });
      visitWithoutPasskeyAutofill(HOST + '/login');
      loginViaForm(PROMPT_USER, PASSWORD);
      gcy('login-button').should('not.exist');
      prompt.assertNotShown();
    });
  });
});

function signIn(username: string, password = PASSWORD) {
  cy.then(() => logout());
  visitWithoutPasskeyAutofill(HOST + '/login');
  loginViaForm(username, password);
  assertSignedIn();
}

function signUp(email: string, password: string) {
  cy.request('POST', API_URL + '/api/public/sign_up', {
    name: 'Test user',
    email,
    password,
    organizationName: 'organization',
    recaptchaToken: 'dummy_token',
  });
}

function signInWithTotp(username: string) {
  cy.then(() => logout());
  visitWithoutPasskeyAutofill(HOST + '/login');
  cy.xpath(getInput('username')).type(username);
  cy.xpath(getInput('password')).type(PASSWORD);
  gcy('login-button').click();
  passkeysTestData.getTotp().then((otp) => {
    cy.xpath(getInput('otp')).type(otp);
  });
  gcy('login-button').click();
  assertSignedIn();
}

function assertSignedIn() {
  waitForGlobalLoading();
  gcy('login-button').should('not.exist');
  gcy('global-user-menu-button').should('be.visible');
}

/**
 * Tokens issued before the jump are expired after it, so every jump has to be followed by a new sign-in.
 */
function moveTimeForwardByDays(days: number) {
  forceDate(Date.now() + days * DAY_MS);
}

function registerPasskey() {
  cy.visit(HOST + '/account/security');
  gcy('passkeys-settings').should('be.visible');
  addDialog.open();
  addDialog.confirmWithPassword(PASSWORD);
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

function createTokenWithNonSuperToken(username: string, description: string) {
  cy.visit(`${HOST}/account/personal-access-tokens`);
  gcy('global-plus-button').click();
  gcy('generate-pat-dialog-description-input').type(description);
  useNonSuperToken(username);
  gcy('global-form-save-button').click();
  gcy('sensitive-protection-dialog').should('be.visible');
}

function confirmWithPassword() {
  gcy('sensitive-dialog-password-input').type(PASSWORD);
  submitSensitiveDialog();
}

function submitSensitiveDialog() {
  gcy('sensitive-protection-dialog').findDcy('global-form-save-button').click();
  gcy('sensitive-protection-dialog').should('not.exist');
}

function assertTokenCreated(description: string) {
  gcy('pat-list-item-alert').should('be.visible');
  gcy('pat-list-item-description').contains(description).should('be.visible');
}
