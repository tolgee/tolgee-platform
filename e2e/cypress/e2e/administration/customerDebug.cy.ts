/// <reference types="cypress" />

import { login, v2apiFetch } from '../../common/apiCalls/common';
import { assertMessage, gcy } from '../../common/shared';
import { administrationTestData } from '../../common/apiCalls/testData/testData';
import {
  debugUserAccount,
  visitAdministration,
} from '../../common/administration';
import { createProject } from '../../common/projects';

describe('Debug customer account', () => {
  beforeEach(() => {
    administrationTestData.clean();
    administrationTestData.generateStandard();
    login('admin@admin.com');
    visitAdministration();
  });

  afterEach(() => {
    administrationTestData.clean();
  });

  it('can login as user and exit', () => {
    debugUserAccount();
    assertDebugFrameVisible();
    gcy('administration-debug-customer-exit-button').click();
    assertDebugFrameNotVisible();
    gcy('administration-users-list-item').should('be.visible');
  });

  it('first projects request after entering debug succeeds', () => {
    cy.intercept('GET', '**/projects-with-stats*').as('projectsWithStats');
    debugUserAccount();
    cy.wait('@projectsWithStats').its('response.statusCode').should('eq', 200);
  });

  it("keeps the admin's UI language while debugging", () => {
    login('user@user.com').then(() =>
      v2apiFetch('user-preferences/set-language/de', { method: 'PUT' })
    );
    login('admin@admin.com');
    debugUserAccount();
    gcy('organization-switch').should('contain', 'John User');
    cy.waitForDom();
    cy.window()
      .its('localStorage')
      .invoke('getItem', '__tolgee_currentLanguage')
      .should('eq', 'en');

    cy.reload();
    gcy('organization-switch').should('contain', 'John User');
    gcy('global-user-menu-button').click();
    gcy('user-menu-language-switch').find('input').should('have.value', 'en');
  });

  it('logging out while debugging ends debug mode', () => {
    debugUserAccount();
    assertDebugFrameVisible();
    gcy('global-user-menu-button').click();
    gcy('user-menu-logout').click();
    cy.window()
      .its('localStorage')
      .invoke('getItem', 'adminJwtToken')
      .should('be.null');
  });

  it('can create project in users organization', () => {
    debugUserAccount();
    cy.waitForDom();
    gcy('organization-switch').contains('John User');
    createProject('Test project', 'John User');
    assertMessage('Project created');
  });
});

function assertDebugFrameVisible() {
  gcy('administration-frame').should('exist');
  gcy('administration-debug-customer-account-message').should('be.visible');
}

function assertDebugFrameNotVisible() {
  gcy('administration-frame').should('not.exist');
  gcy('administration-debug-customer-account-message').should('not.exist');
}
