import { HOST } from '../../common/constants';
import { gcy } from '../../common/shared';
import { login } from '../../common/apiCalls/common';
import { loginViaForm } from '../../common/login';
import { publicProjectsData } from '../../common/apiCalls/testData/testData';
import { waitForGlobalLoading } from '../../common/loading';

describe('Public projects view', () => {
  const visit = () => {
    cy.visit(`${HOST}/public-projects`);
    waitForGlobalLoading();
  };

  beforeEach(() => {
    publicProjectsData.clean();
  });

  afterEach(() => {
    publicProjectsData.clean();
  });

  it('shows the community banner and login/sign-up for a logged-out visitor', () => {
    publicProjectsData.generateStandard();
    visit();
    gcy('community-translation-banner').should('be.visible');
    gcy('guest-login-button').should('be.visible');
    gcy('guest-sign-up-button').should('be.visible');
    gcy('organization-switch').should('not.exist');
    gcy('global-plus-button').should('not.exist');
  });

  it('lists public projects with the public badge + org and hides private ones', () => {
    publicProjectsData.generateStandard();
    visit();
    gcy('dashboard-projects-list-item').should('have.length', 7);
    gcy('project-list-public-badge').should('have.length', 7);
    gcy('global-search-field').should('exist');
    cy.contains('Community Alpha').should('be.visible');
    cy.contains('Community Zeta').should('be.visible');
    cy.contains('Private project').should('not.exist');
    gcy('project-list-more-button').should('not.exist');
    gcy('project-list-translations-button').should('not.exist');
    gcy('project-list-qa-badge-button').should('not.exist');
  });

  it('narrows the list with search', () => {
    publicProjectsData.generateStandard();
    visit();
    gcy('global-search-field').find('input').type('Alpha');
    waitForGlobalLoading();
    gcy('dashboard-projects-list-item').should('have.length', 1);
    cy.contains('Community Alpha').should('be.visible');
    gcy('global-search-field').should('exist');

    gcy('global-search-field').find('input').clear();
    gcy('dashboard-projects-list-item').should('have.length', 7);
    gcy('global-search-field').should('exist');
  });

  it('hides the search field when the project count is at the threshold', () => {
    publicProjectsData.generateFew();
    visit();
    gcy('dashboard-projects-list-item').should('have.length', 5);
    gcy('global-search-field').should('not.exist');
  });

  it('opens a public row read-only for a logged-out visitor', () => {
    publicProjectsData.generateStandard();
    visit();
    gcy('project-list-public-badge').first().click();
    cy.url().should('match', /\/projects\/[0-9]+\/community$/);
    waitForGlobalLoading();
    gcy('community-project-page').should('exist');
    gcy('guest-login-button').should('be.visible');
    gcy('global-user-menu-button').should('not.exist');
  });

  it('links to the project from the row area outside the project name', () => {
    publicProjectsData.generateStandard();
    visit();
    gcy('dashboard-projects-list-item')
      .first()
      .should(($row) => {
        const { left, top } = $row[0].getBoundingClientRect();
        const rowCorner = $row[0].ownerDocument.elementFromPoint(
          left + 5,
          top + 5
        );
        const $link = $row.find('[data-cy="project-list-item-link"]');
        expect(rowCorner).to.equal($link[0]);
        expect($link.attr('href')).to.match(/^\/projects\/[0-9]+\/community$/);
      });
  });

  it('leaves a Ctrl+click on the row link to the browser', () => {
    publicProjectsData.generateStandard();
    visit();
    cy.window().then((win) => {
      cy.stub(win, 'open').as('windowOpen');
      win.addEventListener('click', (e) => e.preventDefault());
    });
    gcy('dashboard-projects-list-item').first().click(5, 5, { ctrlKey: true });
    cy.get('@windowOpen').should('not.have.been.called');
    cy.url().should('match', /\/public-projects$/);
  });

  it('opens a new tab on Ctrl+click on the badge above the row link', () => {
    publicProjectsData.generateStandard();
    visit();
    cy.window().then((win) => {
      cy.stub(win, 'open').as('windowOpen');
    });
    gcy('project-list-public-badge').first().click({ ctrlKey: true });
    cy.get('@windowOpen').should(
      'have.been.calledOnceWith',
      Cypress.sinon.match(/^\/projects\/[0-9]+\/community$/)
    );
    cy.url().should('match', /\/public-projects$/);
  });

  it('returns a logged-out visitor to the opened project after login', () => {
    publicProjectsData.generateStandard();
    visit();
    gcy('dashboard-projects-list-item').first().click();
    cy.url().should('match', /\/projects\/[0-9]+\/community$/);
    waitForGlobalLoading();
    gcy('guest-login-button').click();
    cy.url().should('include', '/login');
    loginViaForm('admin', 'admin');
    cy.url().should('match', /\/projects\/[0-9]+\/community$/);
    gcy('global-user-menu-button').should('be.visible');
  });

  it('opens the project instead of login for a logged-in visitor', () => {
    publicProjectsData.generateStandard();
    login('admin', 'admin');
    visit();
    gcy('community-translation-banner').should('be.visible');
    gcy('dashboard-projects-list-item').first().click();
    cy.url().should('match', /\/projects\/[0-9]+/);
  });
});
