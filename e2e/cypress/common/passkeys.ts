const cdp = (command: string, params: Record<string, unknown> = {}) =>
  cy.then(() =>
    Cypress.automation('remote:debugger:protocol', {
      command,
      params,
    })
  );

export const isVirtualAuthenticatorSupported = () =>
  Cypress.browser.family === 'chromium';

/**
 * Chrome rejects WebAuthn requests of a page without focus, and Cypress' synthetic clicks do not focus it.
 * Re-enabling the WebAuthn domain drops authenticators left over from earlier tests.
 */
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
    .then(() => undefined);

export const removeVirtualAuthenticators = () =>
  cdp('WebAuthn.disable').then(() =>
    cdp('Emulation.setFocusEmulationEnabled', { enabled: false })
  );

/**
 * Makes the passkey request the webapp starts on its own fail, as when the browser refuses a prompt that
 * was not started by a click.
 */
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
