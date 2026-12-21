import { passkeysTestData } from './apiCalls/testData/testData';

export const isVirtualAuthenticatorSupported = () =>
  Cypress.browser.family === 'chromium';

let authenticatorId: string | undefined;

export const addVirtualAuthenticator = () =>
  enableFocusEmulation()
    .then(() => dropLeftoverAuthenticators())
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

export const switchToAnotherDevice = () =>
  cdp('WebAuthn.clearCredentials', { authenticatorId });

export const setVirtualAuthenticatorUserVerified = (isUserVerified: boolean) =>
  cdp('WebAuthn.setUserVerified', { authenticatorId, isUserVerified });

export const holdVirtualAuthenticatorPrompt = () =>
  cdp('WebAuthn.setAutomaticPresenceSimulation', {
    authenticatorId,
    enabled: false,
  });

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

export const useNonSuperToken = (username: string) =>
  passkeysTestData.getNonSuperToken(username).then((token) => {
    window.localStorage.setItem('jwtToken', token);
  });

/**
 * The virtual authenticator answers the username field's autofill request right away, so it is turned off unless
 * the test is about it.
 */
export const visitWithoutPasskeyAutofill = (url: string) =>
  cy.visit(url, {
    onBeforeLoad(win) {
      win.PublicKeyCredential.isConditionalMediationAvailable = () =>
        Promise.resolve(false);
    },
  });

/** Chrome rejects WebAuthn requests of a page without focus, and Cypress' synthetic clicks do not focus it. */
function enableFocusEmulation() {
  return cdp('Emulation.setFocusEmulationEnabled', { enabled: true });
}

function dropLeftoverAuthenticators() {
  return cdp('WebAuthn.disable').then(() => cdp('WebAuthn.enable'));
}

function cdp(command: string, params: Record<string, unknown> = {}) {
  return cy.then(() =>
    Cypress.automation('remote:debugger:protocol', {
      command,
      params,
    })
  );
}
