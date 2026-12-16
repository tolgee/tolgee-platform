import { login } from '../../common/apiCalls/common';
import { workNotificationsTestData } from '../../common/apiCalls/testData/testData';
import { E2NotificationSettings } from '../../compounds/userSettings/E2NotificationSettings';

describe('Notification settings', () => {
  let projectId: number;
  const page = new E2NotificationSettings();

  beforeEach(() => {
    workNotificationsTestData.clean();
    workNotificationsTestData
      .generateStandard()
      .then((r) => r.body)
      .then(({ projects }) => {
        projectId = projects[0].id;
        return login('eva@work.test');
      });
    page.visit();
  });

  afterEach(() => {
    workNotificationsTestData.clean();
  });

  it('toggles a kind', () => {
    page.getToggleInput('NEW_KEYS', 'IN_APP').should('be.checked').click();
    page.getToggleInput('NEW_KEYS', 'IN_APP').should('not.be.checked');
    page.visit();
    page.getToggleInput('NEW_KEYS', 'IN_APP').should('not.be.checked');
    page.getToggleInput('NEW_KEYS', 'EMAIL').should('not.be.checked');
  });

  it('never switches the work emails off and keeps them off', () => {
    page.getToggleInput('NEW_KEYS', 'EMAIL').click();
    page.getToggleInput('NEW_KEYS', 'EMAIL').should('be.checked');

    page.chooseSummaryFrequency('OFF');
    page.getToggleInput('NEW_KEYS', 'EMAIL').should('not.be.checked');
    page.getToggleInput('NEW_KEYS', 'EMAIL').should('be.disabled');
    page.getToggleInput('MENTIONS', 'EMAIL').should('be.enabled');

    page.chooseSummaryFrequency('HOURLY');
    page.getToggleInput('NEW_KEYS', 'EMAIL').should('be.enabled');
    page.getToggleInput('NEW_KEYS', 'EMAIL').should('not.be.checked');
  });

  it('turns on a summary email for one project, and never turns it off', () => {
    const dialogToggle = () =>
      cy
        .gcy('notifications-project-dialog')
        .findDcyAdvanced({
          value: 'notifications-settings-toggle',
          type: 'NEW_KEYS',
          channel: 'EMAIL',
        })
        .find('input');
    page.getToggleInput('NEW_KEYS', 'EMAIL').should('not.be.checked');

    page.openProjectDialog(projectId);
    dialogToggle().should('be.enabled').should('not.be.checked').click();
    cy.gcy('notifications-project-dialog-save').click();
    cy.gcy('notifications-project-dialog').should('not.exist');
    page.openProjectDialog(projectId);
    dialogToggle().should('be.checked');
    cy.get('body').type('{esc}');

    page.chooseSummaryFrequency('OFF');
    page.openProjectDialog(projectId);
    dialogToggle().should('be.disabled').should('not.be.checked');
  });

  it('mutes a project', () => {
    cy.intercept('PUT', '**/v2/notification-settings/projects/*').as(
      'saveProject'
    );
    page.getMuteSwitchInput(projectId).click();
    cy.wait('@saveProject');
    page.visit();
    page.getMuteSwitchInput(projectId).should('be.checked');
    page
      .getProjectElement('notifications-project-settings-button', projectId)
      .should('be.disabled');
  });

  it('sets project languages', () => {
    page.getProjectLanguages(projectId).should('have.length', 2);
    page.openProjectDialog(projectId);
    cy.gcy('notifications-project-dialog-inherited-banner').should('exist');
    page.chooseOnlyGerman();
    cy.gcy('notifications-project-dialog-inherited-banner').should('not.exist');
    cy.intercept('PUT', '**/v2/notification-settings/projects/*').as(
      'saveProject'
    );
    cy.gcy('notifications-project-dialog-save').click();
    cy.wait('@saveProject');
    page.visit();
    page.getProjectLanguages(projectId).should('have.length', 1);
  });

  it('changes the summary frequency', () => {
    page.getSummaryFrequencyInput().should('have.value', 'DAILY');
    page.chooseSummaryFrequency('WEEKLY');
    page.getSummaryFrequencyInput().should('have.value', 'WEEKLY');

    page.visit();
    page.getSummaryFrequencyInput().should('have.value', 'WEEKLY');
  });

  it('resets to global and to defaults', () => {
    page.openProjectDialog(projectId);
    cy.gcy('notifications-project-dialog').within(() =>
      page.getToggleInput('SUGGESTIONS', 'IN_APP').click()
    );
    cy.gcy('notifications-project-dialog-save').click();
    cy.gcy('notifications-project-dialog-save').should('not.exist');

    page.openProjectDialog(projectId);
    cy.gcy('notifications-project-dialog').within(() =>
      page.getToggleInput('SUGGESTIONS', 'IN_APP').should('not.be.checked')
    );
    cy.gcy('notifications-project-dialog-reset').click();
    cy.gcy('notifications-project-dialog-reset').should('not.exist');
    page.openProjectDialog(projectId);
    cy.gcy('notifications-project-dialog').within(() =>
      page.getToggleInput('SUGGESTIONS', 'IN_APP').should('be.checked')
    );
    cy.gcy('notifications-project-dialog-inherited-banner').should('exist');
    cy.get('body').type('{esc}');

    page.getToggleInput('MENTIONS', 'EMAIL').click();
    page.getToggleInput('MENTIONS', 'EMAIL').should('not.be.checked');
    page.getMuteSwitchInput(projectId).click();
    page.getMuteSwitchInput(projectId).should('be.checked');
    page.chooseSummaryFrequency('WEEKLY');
    page.getSummaryFrequencyInput().should('have.value', 'WEEKLY');
    cy.gcy('notifications-settings-reset').click();
    cy.gcy('global-confirmation-confirm').click();

    page.getSummaryFrequencyInput().should('have.value', 'OFF');

    page.getToggleInput('MENTIONS', 'EMAIL').should('be.checked');
    page.getToggleInput('COMMENTS', 'EMAIL').should('be.disabled');
    page.getMuteSwitchInput(projectId).should('not.be.checked');
    cy.gcy('notifications-settings-reset').should('not.be.visible');
  });
});
