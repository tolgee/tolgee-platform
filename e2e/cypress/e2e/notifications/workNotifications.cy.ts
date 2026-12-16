import { internalFetch, login } from '../../common/apiCalls/common';
import { workNotificationsTestData } from '../../common/apiCalls/testData/testData';
import { waitForGlobalLoading } from '../../common/loading';
import { HOST } from '../../common/constants';
import { gcyAdvanced } from '../../common/shared';
import { E2NotificationsPopup } from '../../compounds/notifications/E2NotificationsPopup';

const popup = new E2NotificationsPopup();

describe('work notifications', () => {
  let userId: number;
  let projectId: number;

  beforeEach(() => {
    workNotificationsTestData.clean();
    workNotificationsTestData
      .generateStandard()
      .then((r) => r.body)
      .then(({ users, projects }) => {
        userId = users.find((u) => u.username === 'eva@work.test')!.id;
        projectId = projects[0].id;
        return login('eva@work.test');
      })
      .then(() => cy.visit(`${HOST}`));
    waitForGlobalLoading();
  });

  afterEach(() => {
    workNotificationsTestData.clean();
  });

  it('shows number and reasons, opens the current work and ends on click', () => {
    popup.open();
    popup.getWorkItem('TRANSLATIONS_TO_CHECK').within(() => {
      cy.gcy('notifications-work-count').should(
        'have.attr',
        'data-cy-count',
        '2'
      );
      gcyAdvanced({
        value: 'notifications-work-reason',
        reason: 'OUTDATED',
      }).should('have.attr', 'data-cy-count', '1');
      gcyAdvanced({
        value: 'notifications-work-reason',
        reason: 'QA_ISSUE',
      }).should('have.attr', 'data-cy-count', '1');
    });

    cy.intercept('PUT', '**/v2/notifications/*/close').as('close');
    popup.getWorkItem('TRANSLATIONS_TO_CHECK').click();

    cy.location('search').should('contain', 'notification=');
    cy.gcy('translations-notification-prefilter').should('be.visible');
    cy.gcy('translations-row').should('have.length', 1);

    cy.wait('@close');
    internalFetch('e2e-data/work-notifications/grow', {
      method: 'POST',
      body: { userId, projectId },
    });
    popup.open();
    popup.getWorkItem('TRANSLATIONS_TO_CHECK').should('have.length', 2);
  });

  it('opens the counted new keys', () => {
    popup.open();
    popup.getWorkItem('NEW_KEYS').click();

    cy.location('search').should('contain', 'notification=');
    cy.gcy('translations-notification-prefilter').should('be.visible');
    cy.gcy('translations-row').should('have.length', 2);
  });

  it('opens the new keys of the summary email', () => {
    const until = Date.now() + 24 * 60 * 60 * 1000;
    cy.visit(
      `${HOST}/projects/${projectId}/translations?summaryFrom=0&summaryTo=${until}`
    );

    cy.gcy('translations-summary-prefilter').should('be.visible');
    cy.gcy('translations-row').should('have.length', 2);
  });

  it('open bell shows the new number when it grows', () => {
    popup.open();
    popup
      .getWorkItem('TRANSLATIONS_TO_CHECK')
      .findDcy('notifications-work-count')
      .should('have.attr', 'data-cy-count', '2');

    internalFetch('e2e-data/work-notifications/grow', {
      method: 'POST',
      body: { userId, projectId },
    });

    cy.gcy('notifications-list').should('be.visible');
    popup
      .getWorkItem('TRANSLATIONS_TO_CHECK')
      .findDcy('notifications-work-count')
      .should('have.attr', 'data-cy-count', '3');
  });
});
