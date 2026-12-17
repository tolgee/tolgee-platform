import { login } from '../../common/apiCalls/common';
import { commentMentionsTestData } from '../../common/apiCalls/testData/testData';
import { commentsButton, pickMentionOption } from '../../common/comments';
import { waitForGlobalLoading } from '../../common/loading';
import { gcyAdvanced } from '../../common/shared';
import { API_URL, HOST, PASSWORD } from '../../common/constants';
import { E2NotificationsPopup } from '../../compounds/notifications/E2NotificationsPopup';
import { visitTranslations } from '../../common/translations';

describe('comment mentions', () => {
  let tomId: number;
  let projectId: number;

  beforeEach(() => {
    commentMentionsTestData.clean();
    commentMentionsTestData
      .generateStandard()
      .then((r) => r.body)
      .then(({ users, projects }) => {
        tomId = users.find((u) => u.username === 'tom.novak@mentions.test')!.id;
        projectId = projects[0].id;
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
    cy.intercept('POST', '**/translations/create-comment').as('addComment');
    cy.gcy('translations-comments-input').type('Ping @nov');
    pickMentionOption(tomId);
    gcyAdvanced({ value: 'comment-input-mention', 'user-id': String(tomId) })
      .should('have.text', '@Tom Novak')
      .should('be.visible');
    cy.focused().type('please, not @Tom Novak');
    cy.gcy('translations-comments-input').should('contain.text', 'please, not');
    cy.focused().type('{enter}');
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
    pickMentionOption(tomId);
    cy.focused().type('please{enter}');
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

  it('a mention that arrives while the bell is open shows up at once', () => {
    cy.request({
      url: `${API_URL}/api/public/generatetoken`,
      method: 'POST',
      body: { username: 'anna', password: PASSWORD },
    }).then(({ body: { accessToken } }) => {
      login('tom.novak@mentions.test');
      cy.visit(HOST);
      const popup = new E2NotificationsPopup();
      popup.open();
      cy.gcy('notifications-list').should('be.visible');
      popup.getCommentItem().should('not.exist');

      projectApi(accessToken, `translations?search=greeting`).then((r) => {
        const translationId = r.body._embedded.keys[0].translations.en.id;
        projectApi(accessToken, `translations/${translationId}/comments`, {
          text: `Ping @[user:${tomId}]`,
          state: 'RESOLUTION_NOT_NEEDED',
        });
      });

      popup.getCommentItem().should('be.visible');
    });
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

  function projectApi(annaToken: string, path: string, body?: object) {
    return cy.request({
      url: `${API_URL}/v2/projects/${projectId}/${path}`,
      method: body ? 'POST' : 'GET',
      headers: { Authorization: `Bearer ${annaToken}` },
      body,
    });
  }
});
