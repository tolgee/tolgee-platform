import { gcy, gcyAdvanced } from './shared';

export const isVirtualAuthenticatorSupported = () =>
  Cypress.browser.family === 'chromium';

/**
 * Chrome rejects WebAuthn requests of a page without focus, and Cypress' synthetic clicks do not focus it.
 * Re-enabling the WebAuthn domain drops authenticators left over from earlier tests.
 */
let authenticatorId: string | undefined;

export const addVirtualAuthenticator = () =>
  cdp('Emulation.setFocusEmulationEnabled', { enabled: true })
    .then(() => cdp('WebAuthn.disable'))
    .then(() => cdp('WebAuthn.enable'))
    .then(() =>
      cdp('WebAuthn.addVirtualAuthenticator', {
        options: {
          protocol: 'ctap2',
          transport: 'internal',
          hasResidentKey: true,
          hasUserVerification: true,
          isUserVerified: true,
          automaticPresenceSimulation: true,
        },
      })
    )
    .then((result: { authenticatorId: string }) => {
      authenticatorId = result.authenticatorId;
    });

export const virtualAuthenticatorCredentials = () =>
  cdp('WebAuthn.getCredentials', { authenticatorId }).then(
    (result: { credentials: unknown[] }) => result.credentials
  );

export const clearVirtualAuthenticatorCredentials = () =>
  cdp('WebAuthn.clearCredentials', { authenticatorId });

export const setVirtualAuthenticatorUserVerified = (isUserVerified: boolean) =>
  cdp('WebAuthn.setUserVerified', { authenticatorId, isUserVerified });

export const removeVirtualAuthenticators = () =>
  cdp('WebAuthn.disable').then(() =>
    cdp('Emulation.setFocusEmulationEnabled', { enabled: false })
  );

export const blockAutomaticPasskeyPrompt = () => {
  const state = { blocked: true };
  cy.intercept('POST', '**/authentication-options', (req) => {
    if (state.blocked) {
      req.destroy();
    }
  }).as('automaticPasskeyPrompt');
  return {
    unblock: () =>
      cy.wait('@automaticPasskeyPrompt').then(() => {
        state.blocked = false;
      }),
  };
};

export const addPasskeyDialog = (step: 'confirm' | 'create') =>
  gcyAdvanced({ value: 'passkey-add-dialog', step });

export const openAddPasskeyDialog = () => {
  gcy('passkey-add-button').click();
  addPasskeyDialog('confirm').should('be.visible');
};

export const confirmAddPasskeyWithPassword = (
  password: string,
  otp?: string
) => {
  gcy('passkey-add-dialog')
    .findDcy('sensitive-dialog-password-input')
    .clear()
    .type(password);
  if (otp !== undefined) {
    gcy('passkey-add-dialog')
      .findDcy('sensitive-dialog-otp-input')
      .clear()
      .type(otp);
  }
  gcy('passkey-add-dialog').findDcy('global-form-save-button').click();
};

export const createConfirmedPasskey = () => {
  addPasskeyDialog('create').should('be.visible');
  gcy('passkey-add-create-button').click();
  gcy('passkey-add-dialog').should('not.exist');
};

function cdp(command: string, params: Record<string, unknown> = {}) {
  return cy.then(() =>
    Cypress.automation('remote:debugger:protocol', {
      command,
      params,
    })
  );
}
