import { HOST } from '../../common/constants';
import { gcy } from '../../common/shared';
import { E2GitConnectDialog } from './E2GitConnectDialog';
import { E2GitLabTokenStep } from './E2GitLabTokenStep';

export class E2GitProviderStep {
  shouldOfferGitHubAsInstalled() {
    gcy('git-connect-provider-installed').should('be.visible');
    return this;
  }

  shouldShowComingProviders(count: number) {
    gcy('git-connect-provider-soon')
      .should('have.length', count)
      .each((provider) => cy.wrap(provider).should('be.disabled'));
    return this;
  }

  shouldShowWaitingForOwner() {
    gcy('git-connect-waiting').should('be.visible');
    return this;
  }

  signInOnGitHub() {
    gcy('git-connect-github-button').click();
    return this;
  }

  shouldOfferInstall() {
    gcy('git-connect-install-hint').should('be.visible');
    return this;
  }

  shouldNotOfferInstall() {
    gcy('git-connect-github-button').should('be.visible');
    gcy('git-connect-install-hint').should('not.exist');
    return this;
  }

  /** GitHub itself is not reachable from the tests, so the answer keeps the browser in the app. */
  shouldSendToInstallPage() {
    cy.intercept('GET', '**/git-integration/github/install-url*', {
      url: `${HOST}/projects`,
    }).as('installUrl');
    gcy('git-connect-github-button').click();
    cy.wait('@installUrl');
  }

  shouldShowGitHubNotSetUp() {
    gcy('git-connect-provider-unavailable').should('be.visible');
    gcy('git-connect-github-button').should('be.disabled');
    return this;
  }

  shouldOfferGitLabAsConnected() {
    gcy('git-connect-provider-connected').should('be.visible');
    return this;
  }

  /** GitLab without a kept access token asks for one first. */
  chooseGitLab(): E2GitLabTokenStep {
    gcy('git-connect-gitlab-button').click();
    return new E2GitLabTokenStep();
  }

  /** GitLab with a kept access token goes straight to the Connect form. */
  chooseConnectedGitLab(): E2GitConnectDialog {
    gcy('git-connect-gitlab-button').click();
    return new E2GitConnectDialog();
  }

  chooseGitHub(): E2GitConnectDialog {
    gcy('git-connect-github-button').click();
    return new E2GitConnectDialog();
  }
}
