/// <reference types="cypress" />

import { login, setAdminAccessAllowedIps } from '../../common/apiCalls/common';
import { gcy } from '../../common/shared';
import { administrationTestData } from '../../common/apiCalls/testData/testData';
import {
  debugUserAccount,
  visitAdministration,
} from '../../common/administration';

describe('Admin access from a disallowed IP address', () => {
  beforeEach(() => {
    setAdminAccessAllowedIps([]);
    administrationTestData.clean();
    administrationTestData.generateStandard();
    login('admin@admin.com');
  });

  afterEach(() => {
    setAdminAccessAllowedIps([]);
    administrationTestData.clean();
  });

  it('explains the block and lets the admin in after retrying', () => {
    setAdminAccessAllowedIps(['203.0.113.7']);
    visitAdministration();
    gcy('admin-access-blocked').should('be.visible');
    gcy('administration-organizations-list-item').should('not.exist');

    setAdminAccessAllowedIps([]);
    gcy('admin-access-blocked-retry').click();
    gcy('administration-organizations-list-item').should('be.visible');
  });

  it('ends impersonation', () => {
    debugUserAccount();
    gcy('administration-debug-customer-account-message').should('be.visible');

    setAdminAccessAllowedIps(['203.0.113.7']);
    cy.reload();
    gcy('administration-debug-customer-account-message').should('not.exist');
    visitAdministration();
    gcy('admin-access-blocked').should('be.visible');
  });
});
