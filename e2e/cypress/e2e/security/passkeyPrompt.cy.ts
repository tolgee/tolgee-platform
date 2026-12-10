/// <reference types="cypress" />
import { HOST } from '../../common/constants';
import {
  authProviderChange,
  passkeysTestData,
} from '../../common/apiCalls/testData/testData';
import {
  disableEmailVerification,
  disableOrganizationsSsoProvider,
  enableEmailVerification,
  enableOrganizationsSsoProvider,
  forceDate,
  login,
  logout,
  releaseForcedDate,
} from '../../common/apiCalls/common';
import { getUserListItem } from '../../common/administration';
import { assertSignedIn, loginViaForm } from '../../common/login';
import { gcy, gcyAdvanced } from '../../common/shared';
import {
  addVirtualAuthenticator,
  blockAutomaticPasskeyPrompt,
  isVirtualAuthenticatorSupported,
  removeVirtualAuthenticators,
  useNonSuperToken,
  virtualAuthenticatorCredentials,
  visitWithoutPasskeyAutofill,
} from '../../common/passkeys';
import { E2AccountSecurity } from '../../compounds/userSettings/E2AccountSecurity';
import { E2AddPasskeyDialog } from '../../compounds/userSettings/E2AddPasskeyDialog';
import { E2PasskeyPrompt } from '../../compounds/userSettings/E2PasskeyPrompt';
import { E2PasskeysReviewDialog } from '../../compounds/userSettings/E2PasskeysReviewDialog';

const PROMPT_USER = 'passkeys_prompt_user';
const PROMPT_TOTP_USER = 'passkeys_prompt_totp_user';
const YOUNG_USER = 'passkeys_user';
const UNVERIFIED_USER = 'passkeys_unverified_user';
const ADMIN_USER = 'passkeys_admin_user';
const FORCED_SSO_USER = 'userNoProviderForcedSsoOrganization@org-forced.com';
const QUICK_START_USER = 'passkeys_prompt_quick_start_user';
const RECOVERY_CODE = 'aaaa-bbbb-cccc-dddd';
const PASSWORD = 'admin';
const NEW_PASSWORD = 'super_new_password!1';
const DAY_MS = 24 * 60 * 60 * 1000;

const accountSecurity = new E2AccountSecurity();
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
      signInWithOtp(PROMPT_TOTP_USER, passkeysTestData.getTotp);
      prompt.assertShown('SIGN_IN');
    });

    it('stays away after a sign-in with a recovery code', () => {
      signInWithOtp(PROMPT_TOTP_USER, () => cy.wrap(RECOVERY_CODE));
      prompt.assertNotShown();
    });

    it('asks for a new 2FA code when the one from the sign-in is used again', () => {
      passkeysTestData.getTotp().then((signInOtp) => {
        signInWithOtp(PROMPT_TOTP_USER, () => cy.wrap(signInOtp));
        prompt.assertShown('SIGN_IN');
        prompt.addPasskey();

        addDialog.confirmWithPassword(PASSWORD, signInOtp);
        addDialog.getConfirmError('otp_code_already_used').should('be.visible');
        addDialog.getStep('confirm').should('be.visible');
      });

      passkeysTestData.getTotp().then((nextOtp) => {
        addDialog.confirmWithPassword(PASSWORD, nextOtp);
      });
      addDialog.create();
      virtualAuthenticatorCredentials().should('have.length', 1);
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

      signOutByJumpingDaysAhead(89);
      signIn(PROMPT_USER);
      prompt.assertNotShown();

      signOutByJumpingDaysAhead(91);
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

      signOutByJumpingDaysAhead(91);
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
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);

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

    it('stays away after a recovery code', () => {
      passkeysTestData
        .getTotp()
        .then((otp) => login(PROMPT_TOTP_USER, PASSWORD, otp));
      createTokenWithNonSuperToken(PROMPT_TOTP_USER, 'Recovery token');
      gcy('sensitive-dialog-otp-input').type(RECOVERY_CODE);
      submitSensitiveDialog();
      assertTokenCreated('Recovery token');
      prompt.assertNotShown();
    });

    it('comes back 90 days after "Not now"', () => {
      login(PROMPT_USER, PASSWORD);
      createTokenWithNonSuperToken(PROMPT_USER, 'First token');
      confirmWithPassword();
      prompt.assertShown('STEP_UP');
      prompt.notNow();

      signOutByJumpingDaysAhead(91);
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

    it('stays away when the confirmed operation fails', () => {
      login(PROMPT_USER, PASSWORD);
      createTokenWithNonSuperToken(PROMPT_USER, 'Token');
      cy.intercept('POST', '**/v2/pats', {
        statusCode: 400,
        body: { code: 'unexpected_error_occurred' },
      }).as('retriedOperation');
      confirmWithPassword();
      cy.wait('@retriedOperation');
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

      signOutByJumpingDaysAhead(8);
      signIn(YOUNG_USER);
      prompt.assertShown('SIGN_IN');
    });

    it('from a user who has a passkey', () => {
      login(PROMPT_USER, PASSWORD);
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);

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
      accountSecurity.visit();
      accountSecurity.registerPasskey(PASSWORD);
      accountSecurity.changePassword(PASSWORD, NEW_PASSWORD);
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
        signOutByJumpingDaysAhead(8);
        visitWithoutPasskeyAutofill(HOST + '/login');
        loginViaForm(UNVERIFIED_USER, PASSWORD);
        gcy('login-button').should('not.exist');
        prompt.assertNotShown();
      });
    });

    describe('during a forced SSO migration', () => {
      beforeEach(() => {
        authProviderChange.clean();
        authProviderChange.generateStandard();
        enableOrganizationsSsoProvider();
      });

      afterEach(() => {
        disableOrganizationsSsoProvider();
        authProviderChange.clean();
      });

      it('does not offer anything', () => {
        signOutByJumpingDaysAhead(8);
        visitWithoutPasskeyAutofill(HOST + '/login');
        loginViaForm(FORCED_SSO_USER, PASSWORD);
        gcy('sso-migration-info-text').should('be.visible');
        prompt.assertNotShown();
      });
    });

    it('in an impersonated session', () => {
      login(ADMIN_USER, PASSWORD);
      cy.visit(`${HOST}/administration/users`);
      getUserListItem(PROMPT_USER)
        .findDcy('administration-user-debug-account')
        .click();
      gcy('administration-debug-customer-account-message').should('be.visible');

      createTokenWithNonSuperToken(PROMPT_USER, 'Token');
      confirmWithPassword();
      assertTokenCreated('Token');
      prompt.assertNotShown();
    });

    it('while the quick start guide is open, and offers at the next sign-in after it is closed', () => {
      signIn(QUICK_START_USER);
      gcy('quick-start-dialog').should('be.visible');
      prompt.assertNotShown();

      cy.intercept('PUT', '**/v2/quick-start/set-open/**').as('guideClosed');
      gcy('quick-start-close').click();
      cy.wait('@guideClosed').its('response.statusCode').should('eq', 200);

      signIn(QUICK_START_USER);
      prompt.assertShown('SIGN_IN');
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

function signInWithOtp(
  username: string,
  getOtp: () => Cypress.Chainable<string>
) {
  cy.then(() => logout());
  visitWithoutPasskeyAutofill(HOST + '/login');
  getOtp().then((otp) => loginViaForm(username, PASSWORD, otp));
  assertSignedIn();
}

function signOutByJumpingDaysAhead(days: number) {
  forceDate(Date.now() + days * DAY_MS);
  cy.then(() => logout());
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
  gcyAdvanced({ value: 'pat-list-item', description }).should('be.visible');
}
