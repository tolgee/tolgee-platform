import { gcy } from '../../common/shared';
import { E2GitConnectDialog } from './E2GitConnectDialog';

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

  chooseGitHub(): E2GitConnectDialog {
    gcy('git-connect-github-button').click();
    return new E2GitConnectDialog();
  }
}
