import { login } from '../../common/apiCalls/common';
import { commentMentionsTestData } from '../../common/apiCalls/testData/testData';
import { commentsButton } from '../../common/comments';
import { waitForGlobalLoading } from '../../common/loading';
import { gcyAdvanced } from '../../common/shared';
import { HOST } from '../../common/constants';
import { E2NotificationsPopup } from '../../compounds/notifications/E2NotificationsPopup';
import { visitTranslations } from '../../common/translations';

describe('comment mentions', () => {
  let tomId: number;

  beforeEach(() => {
    commentMentionsTestData.clean();
    commentMentionsTestData
      .generateStandard()
      .then((r) => r.body)
      .then(({ users, projects }) => {
        tomId = users.find((u) => u.username === 'tom.novak@mentions.test')!.id;
        login('anna');
        visitTranslations(projects[0].id);
      });
    waitForGlobalLoading();
    commentsButton('greeting', 'en').click();
    waitForGlobalLoading();
  });

  afterEach(() => {
    commentMentionsTestData.clean();
  });

  it('autocomplete inserts a mention', () => {
    cy.intercept('POST', '**/comments').as('addComment');
    cy.gcy('translations-comments-input').type('Ping @nov');
    gcyAdvanced({
      value: 'comment-mention-option',
      'user-id': String(tomId),
    }).should('be.visible');
    cy.gcy('translations-comments-input').type('{enter}');
    gcyAdvanced({ value: 'comment-input-mention', 'user-id': String(tomId) })
      .should('have.text', '@Tom Novak')
      .should('be.visible');
    cy.gcy('translations-comments-input').type('please, not @Tom Novak{enter}');
    cy.wait('@addComment')
      .its('request.body.text')
      .should('eq', `Ping @[user:${tomId}] please, not @Tom Novak`);
    waitForGlobalLoading();

    cy.gcy('comment-mention').should('have.length', 3);
    gcyAdvanced({ value: 'comment-mention', 'user-id': String(tomId) }).should(
      'have.length',
      2
    );
  });

  it('notifies the mentioned person, and the bell opens the thread', () => {
    cy.gcy('translations-comments-input').type('Ping @nov');
    gcyAdvanced({
      value: 'comment-mention-option',
      'user-id': String(tomId),
    }).should('be.visible');
    cy.gcy('translations-comments-input').type('{enter}please{enter}');
    waitForGlobalLoading();

    login('tom.novak@mentions.test');
    cy.visit(HOST);
    const popup = new E2NotificationsPopup();
    popup.open();
    popup.getCommentItem().should('be.visible').click();

    cy.gcy('translations-comments-input').should('be.visible');
    cy.gcy('comment-text')
      .findDcyAdvanced({ value: 'comment-mention', 'user-id': String(tomId) })
      .should('have.length', 2);
  });

  it('shows the current name', () => {
    gcyAdvanced({ value: 'comment-mention', 'user-id': String(tomId) }).should(
      'contain.text',
      'Tom Novak'
    );
    gcyAdvanced({ value: 'comment-mention', 'user-id': '999999999' }).should(
      'not.contain.text',
      '999999999'
    );
  });
});
