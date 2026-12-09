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
        return login('eva');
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
    page.getToggleInput('NEW_KEYS', 'EMAIL').should('be.checked');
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

    page.getToggleInput('COMMENTS', 'EMAIL').click();
    page.getToggleInput('COMMENTS', 'EMAIL').should('not.be.checked');
    page.getMuteSwitchInput(projectId).click();
    page.getMuteSwitchInput(projectId).should('be.checked');
    page.chooseSummaryFrequency('WEEKLY');
    page.getSummaryFrequencyInput().should('have.value', 'WEEKLY');
    cy.gcy('notifications-settings-reset').click();
    cy.gcy('global-confirmation-confirm').click();

    page.getSummaryFrequencyInput().should('have.value', 'DAILY');

    page.getToggleInput('COMMENTS', 'EMAIL').should('be.checked');
    page.getMuteSwitchInput(projectId).should('not.be.checked');
    cy.gcy('notifications-settings-reset').should('not.be.visible');
  });
});
