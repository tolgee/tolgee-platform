import { gcy, gcyAdvanced } from '../../common/shared';
import { waitForGlobalLoading } from '../../common/loading';

type Trigger = 'SIGN_IN' | 'STEP_UP';

const WAIT_BEFORE_ASSERTING_NO_PROMPT_MS = 1500;

export class E2PasskeyPrompt {
  getRoot() {
    return gcy('passkey-prompt-dialog');
  }

  assertShown(trigger: Trigger) {
    gcyAdvanced({ value: 'passkey-prompt-dialog', trigger }).should(
      'be.visible'
    );
    this.getRoot().findDcy('passkey-prompt-add').should('be.visible');
    this.getRoot().findDcy('passkey-prompt-not-now').should('be.visible');
  }

  assertNotShown() {
    waitForGlobalLoading();
    cy.wait(WAIT_BEFORE_ASSERTING_NO_PROMPT_MS);
    this.getRoot().should('not.exist');
  }

  notNow() {
    this.expectSkip(() =>
      this.getRoot().findDcy('passkey-prompt-not-now').click()
    );
    this.getRoot().should('not.exist');
  }

  closeWithEscape() {
    this.expectSkip(() => cy.get('body').type('{esc}'));
    this.getRoot().should('not.exist');
  }

  addPasskey() {
    this.getRoot().findDcy('passkey-prompt-add').click();
    this.getRoot().should('not.exist');
  }

  expectSkip(action: () => void) {
    cy.intercept('PUT', '**/v2/user/passkeys/prompt-skipped').as(
      'passkeyPromptSkipped'
    );
    action();
    return cy
      .wait('@passkeyPromptSkipped')
      .its('response.statusCode')
      .should('eq', 200);
  }
}
