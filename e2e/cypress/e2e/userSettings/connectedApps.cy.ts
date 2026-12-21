import { HOST } from '../../common/constants';
import { connectedAppsTestData } from '../../common/apiCalls/testData/testData';
import { login } from '../../common/apiCalls/common';
import { confirmStandard, gcy } from '../../common/shared';
import { E2AccountSecurity } from '../../compounds/userSettings/E2AccountSecurity';

describe('Connected apps', () => {
  beforeEach(() => {
    connectedAppsTestData.clean();
    connectedAppsTestData.generateStandard();
    login('connected-apps@tolgee.io', 'admin');
    cy.visit(`${HOST}/account/security`);
  });

  afterEach(() => {
    connectedAppsTestData.clean();
  });

  const accountSecurity = new E2AccountSecurity();

  it('lists the authorized apps', () => {
    gcy('account-security-connected-apps').should('be.visible');
    gcy('connected-app-list-item').should('have.length', 2);
    accountSecurity.getConnectedAppRow('tolgee-cli').should('exist');
    // the CLI grant is bound to the fixture's own project, not left resolving to a literal "0"
    accountSecurity
      .getConnectedAppRow('tolgee-cli')
      .findDcy('connected-app-projects')
      .should('contain', 'test_project');
  });

  it('disconnects an app', () => {
    accountSecurity
      .getConnectedAppRow('tolgee-cli')
      .findDcy('connected-app-revoke-button')
      .click();
    confirmStandard();

    gcy('connected-app-list-item').should('have.length', 1);
    accountSecurity.getConnectedAppRow('tolgee-cli').should('not.exist');
  });

  it('hides the section once nothing is connected', () => {
    gcy('connected-app-list-item').each(($row) => {
      cy.wrap($row).findDcy('connected-app-revoke-button').click();
      confirmStandard();
    });

    gcy('account-security-connected-apps').should('not.exist');
  });
});
