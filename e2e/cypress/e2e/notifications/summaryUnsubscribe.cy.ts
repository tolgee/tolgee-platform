import { internalFetch, login } from '../../common/apiCalls/common';
import { workNotificationsTestData } from '../../common/apiCalls/testData/testData';
import { HOST } from '../../common/constants';
import { gcyAdvanced } from '../../common/shared';
import { E2NotificationSettings } from '../../compounds/userSettings/E2NotificationSettings';

describe('summary email unsubscribe link', () => {
  let token: string;

  beforeEach(() => {
    workNotificationsTestData.clean();
    workNotificationsTestData
      .generateStandard()
      .then((r) => r.body)
      .then(({ users }) => {
        const userId = users.find((u) => u.username === 'eva@work.test')!.id;
        return internalFetch(
          'e2e-data/work-notifications/summary-unsubscribe-token',
          { method: 'POST', body: { userId } }
        );
      })
      .then((r) => {
        token = r.body;
      });
  });

  afterEach(() => {
    workNotificationsTestData.clean();
  });

  it('stops the summary email without signing in, and asks no reason outside Cloud', () => {
    cy.visit(`${HOST}/unsubscribe/summary?token=${token}`);
    cy.gcy('summary-unsubscribe-reason').should('not.exist');
    cy.gcy('summary-unsubscribe-button').click();
    cy.gcy('summary-unsubscribe-done').should('be.visible');

    login('eva@work.test');
    const settings = new E2NotificationSettings();
    settings.visit();
    settings.getSummaryFrequencyInput().should('have.value', 'OFF');
  });

  it('asks for the reason on Cloud and sends it', () => {
    cy.intercept('GET', '**/v2/public/initial-data', (req) =>
      req.continue((res) => {
        res.body.serverConfiguration.billing.enabled = true;
      })
    );
    cy.intercept('POST', '**/api/public/notifications/summary-unsubscribe*').as(
      'unsubscribe'
    );
    cy.visit(`${HOST}/unsubscribe/summary?token=${token}`);
    gcyAdvanced({
      value: 'summary-unsubscribe-reason',
      reason: 'OTHER',
    }).click();
    cy.gcy('summary-unsubscribe-other-text')
      .find('textarea')
      .first()
      .type('Too late in the week');
    cy.gcy('summary-unsubscribe-button').click();

    cy.wait('@unsubscribe').its('request.body').should('deep.equal', {
      reason: 'OTHER',
      otherText: 'Too late in the week',
    });
    cy.gcy('summary-unsubscribe-done').should('be.visible');
  });

  it('says when the link does not work', () => {
    cy.visit(`${HOST}/unsubscribe/summary?token=broken`);
    cy.gcy('summary-unsubscribe-button').click();
    cy.gcy('summary-unsubscribe-invalid-link').should('be.visible');
    cy.gcy('summary-unsubscribe-button').should('not.exist');
  });
});
