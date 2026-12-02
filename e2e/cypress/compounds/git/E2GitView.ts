import { gcy, visitProjectDeveloperGit } from '../../common/shared';
import { E2GitRepositoryCard } from './E2GitRepositoryCard';

export class E2GitView {
  visit(projectId: number) {
    visitProjectDeveloperGit(projectId);
  }

  openFromDeveloperMenu() {
    gcy('developer-menu-git').click();
    gcy('git-subtitle').should('be.visible');
  }

  repositoryCard(name: string): E2GitRepositoryCard {
    return new E2GitRepositoryCard(name);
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

  shouldShowNotConfigured() {
    gcy('git-not-configured').should('be.visible');
    gcy('git-repository-card').should('not.exist');
  }
}
