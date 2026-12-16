import { HOST } from '../../common/constants';
import {
  gcy,
  gcyAdvanced,
  visitProjectDeveloperGit,
} from '../../common/shared';
import { E2GitConnectDialog } from './E2GitConnectDialog';
import { E2GitProviderStep } from './E2GitProviderStep';
import { E2GitRepositoryCard } from './E2GitRepositoryCard';

export class E2GitView {
  visit(projectId: number) {
    visitProjectDeveloperGit(projectId);
  }

  /**
   * Answers the check of the branches in the browser. The fake provider of the E2E backend keeps
   * its repositories between tests, so a real check of rows that come from test data would depend
   * on the tests that ran before.
   */
  stubBranchCheck() {
    cy.intercept('POST', '**/git-repositories/check*', { statusCode: 200 }).as(
      'gitCheck'
    );
    return this;
  }

  /** An organization the GitHub App is not installed for: test data always brings repositories. */
  stubNoGitHubRepositories() {
    cy.intercept('GET', '**/git-integration/github/repositories*', []);
    return this;
  }

  /** Answers for GitHub: signing in and installing the app both come straight back. */
  stubGitHubReturns() {
    const url = `${HOST}/git-integration/github/callback?code=code&state=state`;
    cy.intercept('GET', '**/git-integration/github/authorize-url*', { url });
    cy.intercept('GET', '**/git-integration/github/install-url*', { url }).as(
      'installUrl'
    );
    cy.intercept('POST', '**/git-integration/github/return*', {
      statusCode: 200,
    });
    return this;
  }

  shouldHaveGoneToInstallPage(times: number) {
    cy.get('@installUrl.all').should('have.length', times);
    return this;
  }

  /** The address the return from GitHub ends on. It opens the Connect dialog. */
  visitAfterGitHubReturn(projectId: number): E2GitProviderStep {
    cy.visit(`${HOST}/projects/${projectId}/developer/git?connect=1`);
    return new E2GitProviderStep();
  }

  shouldHaveCheckedBranches(times: number) {
    cy.get('@gitCheck.all').should('have.length', times);
  }

  openFromDeveloperMenu() {
    gcy('developer-menu-git').click();
    gcy('git-subtitle').should('be.visible');
  }

  repositoryCard(name: string): E2GitRepositoryCard {
    return new E2GitRepositoryCard(name);
  }

  openProviders(): E2GitProviderStep {
    gcy('git-connect-another-button').click();
    return new E2GitProviderStep();
  }

  openConnectAnotherDialog(): E2GitConnectDialog {
    return this.openProviders().chooseGitHub();
  }

  openConnectDialog(): E2GitConnectDialog {
    gcy('git-connect-button').click();
    return new E2GitProviderStep().chooseGitHub();
  }

  shouldHaveRepositoryCards(name: string, count: number) {
    gcyAdvanced({ value: 'git-repository-card', name }).should(
      'have.length',
      count
    );
  }

  shouldOfferAnotherRepository() {
    gcy('git-connect-another-button').should('be.visible');
    gcy('git-connect-button').should('not.exist');
  }

  shouldBeEmpty() {
    gcy('git-repository-card').should('not.exist');
    gcy('git-empty').should('be.visible');
    gcy('git-connect-button').should('be.visible');
  }

  shouldShowDisabledFeature() {
    gcy('disabled-feature-banner').should('be.visible');
  }
}
