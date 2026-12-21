import { HOST } from './constants';
import { gcyAdvanced } from './shared';

export const visitAdministration = () => {
  cy.visit(`${HOST}/administration/organizations`);
};

export function getUserListItem(username = 'user@user.com') {
  return gcyAdvanced({ value: 'administration-users-list-item', username });
}

export function debugUserAccount(username?: string) {
  visitAdministration();
  cy.gcy('settings-menu-item').contains('Users').click();
  getUserListItem(username)
    .findDcy('administration-user-debug-account')
    .click();
}
