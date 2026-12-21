/// <reference types="cypress" />

import {
  login,
  setOrganizationCreationAllowed,
} from '../../common/apiCalls/common';
import {
  assertMessage,
  confirmStandard,
  gcy,
  selectInSelect,
} from '../../common/shared';
import 'cypress-file-upload';
import { administrationTestData } from '../../common/apiCalls/testData/testData';
import { HOST } from '../../common/constants';
import {
  getUserListItem,
  visitAdministration,
} from '../../common/administration';

const ADMIN = 'admin@admin.com';
const USER = 'user@user.com';

describe('Administration', () => {
  beforeEach(() => {
    administrationTestData.clean();
    administrationTestData.generate().then((res) => {});
    login('admin@admin.com');
    visitAdministration();
  });

  afterEach(() => {
    administrationTestData.clean();
    setOrganizationCreationAllowed(true);
  });

  it('gets to the administration via menu', () => {
    visit();
    gcy('global-user-menu-button').click();
    gcy('user-menu-server-administration').click();
    gcy('settings-menu-item').contains('Organizations').should('be.visible');
  });

  it('there is no administration button for standard user', () => {
    login('user@user.com');
    visit();
    gcy('global-user-menu-button').click();
    gcy('user-menu-server-administration').should('not.exist');
  });

  it('can access organization projects', () => {
    visitAdministration();
    getOrganizationListItem()
      .findDcy('administration-organizations-projects-button')
      .click();
    assertAdminFrameVisible();
    gcy('global-base-view-title').contains('Projects');
  });

  it('can access organization settings', () => {
    visitAdministration();
    getOrganizationListItem()
      .findDcy('administration-organizations-settings-button')
      .click();
    assertAdminFrameVisible();
    cy.contains('Organization profile').should('be.visible');
  });

  it('can change user permission', () => {
    visitAdministration();
    gcy('settings-menu-item').contains('Users').click();
    changeUserRole(USER, 'Admin');
    changeUserRole(USER, 'Supporter');
    changeUserRole(USER, 'User');
    getUserRoleSelect(ADMIN)
      .find('div')
      .should('have.attr', 'aria-disabled', 'true');
  });

  it('can delete user', () => {
    visitAdministration();
    gcy('settings-menu-item').contains('Users').click();
    getUserListItem(USER).findDcy('administration-user-menu').click();
    cy.gcy('administration-user-delete-user').click();
    confirmStandard();
    assertMessage('User deleted');
    getUserListItem(USER).should('not.exist');
  });

  it('only admin can add organization when userCanCreateOrganizations = false', () => {
    login('user@user.com');
    setOrganizationCreationAllowed(false);
    visit();
    assertOrganizationAddButtonNotVisible();
    login('admin@admin.com');
    visit();
    assertOrganizationAddButtonVisible();
    setOrganizationCreationAllowed(true);
    login('user@user.com');
    visit();
    assertOrganizationAddButtonVisible();
  });
});

const visit = () => {
  cy.visit(HOST);
};

function getOrganizationListItem() {
  return cy
    .contains('John User')
    .closestDcy('administration-organizations-list-item')
    .parent();
}

function assertAdminFrameVisible() {
  gcy('administration-access-message').should('be.visible');
  gcy('administration-frame').should('exist');
}

function getUserRoleSelect(user: string) {
  return getUserListItem(user).findDcy('administration-user-role-select');
}

function changeUserRole(user: string, role: 'Admin' | 'Supporter' | 'User') {
  selectInSelect(getUserRoleSelect(user), role);
  confirmStandard();
  assertMessage('Role changed');
}

function openUserMenuOrganizationSwitch() {
  gcy('global-user-menu-button').click();
  gcy('user-menu-organization-switch').click();
}

function assertOrganizationAddButtonVisible() {
  openUserMenuOrganizationSwitch();
  gcy('switch-popover-new').should('be.visible');
}

function assertOrganizationAddButtonNotVisible() {
  openUserMenuOrganizationSwitch();
  gcy('switch-popover-new').should('not.exist');
}
