import { createUser, deleteUserSql, login } from '../../common/apiCalls/common';
import { HOST } from '../../common/constants';
import { waitForGlobalLoading } from '../../common/loading';
import { gcyAdvanced } from '../../common/shared';

describe('Time zone', () => {
  const EMAIL = 'timezone@tolgee.io';
  const PASSWORD = 'timezoneeeee';

  beforeEach(() => {
    createUser(EMAIL, PASSWORD);
    login(EMAIL, PASSWORD);
  });

  afterEach(() => {
    deleteUserSql(EMAIL);
  });

  it('edits the time zone on the profile', () => {
    const browserTimeZone = Intl.DateTimeFormat().resolvedOptions().timeZone;
    const otherTimeZone =
      browserTimeZone === 'Asia/Tokyo' ? 'America/Lima' : 'Asia/Tokyo';
    cy.intercept('PUT', '**/v2/user-preferences/set-time-zone').as(
      'browserWrite'
    );
    cy.visit(HOST + '/account/profile');
    cy.wait('@browserWrite');
    cy.gcy('user-profile-time-zone')
      .find('input')
      .should('contain.value', browserTimeZone);

    cy.gcy('user-profile-time-zone').find('input').clear().type(otherTimeZone);
    gcyAdvanced({
      value: 'user-profile-time-zone-option',
      zone: otherTimeZone,
    }).click();
    cy.intercept('PUT', '**/v2/user').as('saveUser');
    cy.gcy('global-form-save-button').click();
    cy.wait('@saveUser');

    cy.reload();
    cy.gcy('user-profile-time-zone')
      .find('input')
      .should('contain.value', otherTimeZone);
  });

  it('keeps profile edits made before the browser time zone is saved', () => {
    let saveBrowserTimeZone: () => void;
    const nameIsEdited = new Promise<void>((resolve) => {
      saveBrowserTimeZone = resolve;
    });
    cy.intercept('PUT', '**/v2/user-preferences/set-time-zone', (req) =>
      nameIsEdited.then(() => req.continue())
    );
    cy.visit(HOST + '/account/profile');
    cy.get('form').findInputByName('name').clear().type('Edited name');

    cy.intercept('GET', '**/v2/user-preferences').as('reloadPreferences');
    cy.then(() => saveBrowserTimeZone());
    cy.wait('@reloadPreferences');
    waitForGlobalLoading();

    cy.get('form').findInputByName('name').should('have.value', 'Edited name');
  });
});
