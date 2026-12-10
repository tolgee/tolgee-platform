import { HOST } from '../../common/constants';
import { login } from '../../common/apiCalls/common';
import { goToProjectTestData } from '../../common/apiCalls/testData/testData';
import { gcy, gcyAdvanced } from '../../common/shared';
import { waitForGlobalLoading } from '../../common/loading';
import { loginViaForm } from '../../common/login';

describe('Universal project link', () => {
  let projectIds: Record<string, number>;

  beforeEach(() => {
    goToProjectTestData.clean();
    goToProjectTestData.generateStandard().then((res) => {
      projectIds = {};
      res.body.projects.forEach((project) => {
        projectIds[project.name] = project.id;
      });
    });
  });

  afterEach(() => {
    goToProjectTestData.clean();
  });

  it('opens the section of the only project', () => {
    login('goToProjectSingle');
    cy.visit(`${HOST}/go-to-project?path=import`);
    waitForGlobalLoading();
    cy.url().should(
      'include',
      `/projects/${projectIds['Single Project']}/import`
    );
  });

  it('sends a user without projects to the create project form', () => {
    login('goToProjectNone');
    cy.visit(`${HOST}/go-to-project?path=import`);
    waitForGlobalLoading();
    cy.url().should('include', '/projects/add');
  });

  it('lets a user with projects in two organizations pick one', () => {
    login('goToProjectMany');
    cy.visit(`${HOST}/go-to-project?path=translations&utm_source=newsletter`);
    waitForGlobalLoading();
    gcy('go-to-project-item').should('have.length', 2);
    gcyAdvanced({ value: 'go-to-project-item', name: 'Single Project' })
      .should('contain', 'Acme')
      .click();
    cy.url().should(
      'include',
      `/projects/${projectIds['Single Project']}/translations`
    );
    cy.url().should('include', 'utm_source=newsletter');
  });

  it('opens the project main page for a section that tries to leave it', () => {
    login('goToProjectSingle');
    cy.visit(`${HOST}/go-to-project?path=../../administration`);
    waitForGlobalLoading();
    cy.location('pathname').should(
      'eq',
      `/projects/${projectIds['Single Project']}`
    );
  });

  it('continues to the section after a logged-out user signs in', () => {
    cy.visit(`${HOST}/go-to-project?path=import`);
    cy.url().should('include', '/login');
    loginViaForm('goToProjectSingle');
    cy.url().should(
      'include',
      `/projects/${projectIds['Single Project']}/import`
    );
  });
});
