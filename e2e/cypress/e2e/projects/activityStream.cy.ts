import {
  createKey,
  login,
  setTranslations,
  v2apiFetch,
} from '../../common/apiCalls/common';
import { commentMentionsTestData } from '../../common/apiCalls/testData/testData';
import { HOST } from '../../common/constants';
import { waitForGlobalLoading } from '../../common/loading';
import { gcy } from '../../common/shared';
import { E2ActivityStream } from '../../compounds/E2ActivityStream';

describe('Activity stream', () => {
  const stream = new E2ActivityStream();
  let projectId: number;
  let tomId: number;

  beforeEach(() => {
    commentMentionsTestData.clean();
    commentMentionsTestData
      .generateStandard()
      .then((r) => r.body)
      .then(({ users, projects }) => {
        projectId = projects[0].id;
        tomId = users.find((u) => u.username === 'tom.novak@mentions.test')!.id;
        login('anna').then(() => {
          createKey(projectId, 'farewell', { en: 'Bye' });
          setTranslations(projectId, 'greeting', { en: 'Good morning' });
          addComment(`Please check, @[user:${tomId}]`);
        });
        login('tom.novak@mentions.test').then(() => {
          setTranslations(projectId, 'farewell', { en: 'See you' });
        });
        login('anna');
      });
  });

  afterEach(() => {
    commentMentionsTestData.clean();
  });

  it('opens from the dashboard and expands a change', () => {
    cy.visit(`${HOST}/projects/${projectId}`);
    gcy('dashboard-activity-stream-link').click();
    gcy('activity-stream-list').should('be.visible');
    stream
      .getActivity('SET_TRANSLATIONS')
      .should('have.length', 2)
      .last()
      .click();
    gcy('activity-translation-changes')
      .should('contain', 'Good morning')
      .and('contain', 'Hello');
  });

  it('shows all changes of a large import in a table', () => {
    const keys = Array.from({ length: 45 }, (_, i) => ({
      name: `imported-${i}`,
      translations: { en: `Text ${i}` },
    }));
    v2apiFetch(`projects/${projectId}/keys/import`, {
      method: 'POST',
      body: { keys },
    });
    stream.visit(projectId).getActivity('IMPORT').click();
    gcy('activity-translation-changes-key').should('have.length', 40);
    cy.scrollTo('bottom');
    gcy('activity-translation-changes-key')
      .should('have.length', 45)
      .last()
      .should('contain', 'Text 44');
  });

  it('shows the name of a mentioned person', () => {
    stream.visit(projectId).expandWithButton('TRANSLATION_COMMENT_ADD');
    gcy('activity-detail').should('contain', '@Tom Novak');
  });

  it('filters by activity and keeps the filter in the URL', () => {
    stream.visit(projectId).openActivityFilter().toggleAll();
    gcy('activity-stream-list').should('not.exist');
    stream.toggleGroup('KEYS').assertOnlyType('CREATE_KEY');

    cy.reload();
    waitForGlobalLoading();
    stream.assertOnlyType('CREATE_KEY');
  });

  it('selects a single activity with the keyboard', () => {
    stream
      .visit(projectId)
      .openActivityFilter()
      .toggleAll()
      .expandGroupWithKeyboard('COMMENTS')
      .toggleOptionWithKeyboard('COMMENT_ADDED')
      .assertOnlyType('TRANSLATION_COMMENT_ADD');
  });

  it('filters comments with a mention', () => {
    addComment('Nobody mentioned');
    stream.visit(projectId, '?type=COMMENT_MENTION');
    stream.getActivity('TRANSLATION_COMMENT_ADD').should('have.length', 1);
    stream.assertOnlyType('TRANSLATION_COMMENT_ADD');
  });

  it('filters out my own activity', () => {
    stream.visit(projectId).openPersonFilter().toggleEveryoneExceptMe();
    stream.closeFilter();
    assertOnlyTomsChange();
  });

  it('shows only the picked person', () => {
    stream
      .visit(projectId)
      .openPersonFilter()
      .toggleAll()
      .toggleOption(String(tomId))
      .closeFilter();
    assertOnlyTomsChange();
    cy.url().should('include', `user=${tomId}`);
  });

  it('filters by language', () => {
    v2apiFetch(`projects/${projectId}/languages`, {
      method: 'POST',
      body: {
        name: 'German',
        originalName: 'Deutsch',
        tag: 'de',
        flagEmoji: '🇩🇪',
      },
    });
    stream.visit(projectId, '?language=de').assertOnlyType('CREATE_LANGUAGE');
    stream.visit(projectId, '?language=en');
    stream.getActivity('SET_TRANSLATIONS').should('exist');
    stream.getActivity('CREATE_LANGUAGE').should('not.exist');
    stream.visit(projectId, '?language=!de');
    stream.getActivity('SET_TRANSLATIONS').should('exist');
    stream.getActivity('CREATE_LANGUAGE').should('not.exist');
    stream.visit(projectId, '?language=xx').assertEmpty();
  });

  it('filters by time', () => {
    stream.visit(projectId).openTimeFilter().chooseTime('YESTERDAY');
    stream.assertEmpty();
    stream.openTimeFilter().chooseTime('TODAY');
    stream.getActivity('CREATE_KEY').should('exist');

    stream.visit(projectId, '?time=2020-01-01_2020-01-31').assertEmpty();
  });

  it('loads older activity while scrolling and keeps the filter', () => {
    Cypress._.times(30, (i) => createKey(projectId, `key ${i}`, {}));
    stream.visit(projectId, '?type=CREATE_KEY');
    stream.getActivity('CREATE_KEY').should('have.length', 30);
    stream.getActivity('CREATE_KEY').last().scrollIntoView();
    stream
      .getActivity('CREATE_KEY')
      .should('have.length', 31)
      .last()
      .should('contain', 'farewell');
    stream.assertOnlyType('CREATE_KEY');
  });

  it('offers a retry when loading fails', () => {
    const streamUrl = '/v2/projects/*/activity/stream*';
    cy.intercept('GET', streamUrl, { statusCode: 429, body: {} });
    stream.visit(projectId);
    gcy('activity-load-more').should('be.visible');
    gcy('global-empty-state').should('not.exist');

    cy.intercept('GET', streamUrl, (req) => req.continue());
    gcy('activity-load-more').click();
    stream.getActivity('CREATE_KEY').should('be.visible');
  });

  it('offers a retry when the languages of the filter fail to load', () => {
    const languagesUrl = '/v2/projects/*/languages?size=1000';
    cy.intercept('GET', languagesUrl, { statusCode: 429, body: {} });
    stream.visit(projectId, '?language=en');
    gcy('activity-load-more').should('be.visible');

    cy.intercept('GET', languagesUrl, (req) => req.continue());
    gcy('activity-load-more').click();
    stream.getActivity('SET_TRANSLATIONS').should('exist');
  });

  it('retries the dashboard list without reloading the dashboard', () => {
    const streamUrl = '/v2/projects/*/activity/stream*';
    cy.intercept('GET', streamUrl, { statusCode: 429, body: {} });
    cy.visit(`${HOST}/projects/${projectId}`);
    gcy('activity-load-more').should('be.visible');

    cy.intercept('GET', streamUrl, (req) => {
      req.continue((res) => {
        res.setDelay(1000);
      });
    });
    gcy('activity-load-more').click();
    gcy('activity-load-more').should('not.exist');
    gcy('project-dashboard-activity-chart').should('be.visible');
    stream.getActivity('CREATE_KEY').should('exist');
  });

  it('shows the changed text on the dashboard', () => {
    stream
      .visitDashboard(projectId)
      .getActivity('SET_TRANSLATIONS')
      .last()
      .findDcy('activity-revision-preview')
      .should('contain', 'Hello')
      .and('contain', 'Good morning');
  });

  it('filters the dashboard list', () => {
    cy.visit(`${HOST}/projects/${projectId}`);
    stream
      .openDashboardActivityFilter()
      .toggleAll()
      .toggleGroup('COMMENTS')
      .assertOnlyType('TRANSLATION_COMMENT_ADD');
  });

  it('does not offer people to a community viewer', () => {
    login('zed@mentions.test');
    stream.visit(projectId);
    stream.getActivity('SET_TRANSLATIONS').should('exist');
    stream.getActivity('CREATE_KEY').should('not.exist');
    gcy('activity-stream-filter-activity').should('be.visible');
    gcy('activity-stream-filter-user').should('not.exist');
  });

  it('ignores a person in the URL for a community viewer', () => {
    login('zed@mentions.test');
    stream.visit(projectId, `?user=${tomId}`);
    stream.getActivity('TRANSLATION_COMMENT_ADD').should('exist');
  });

  const assertOnlyTomsChange = () => {
    gcy('activity-revision-row').should('have.length', 1).click();
    gcy('activity-translation-changes').should('contain', 'See you');
  };

  const addComment = (text: string) =>
    v2apiFetch(`projects/${projectId}/translations?search=greeting`).then(
      (r) => {
        const key = r.body._embedded.keys[0];
        v2apiFetch(
          `projects/${projectId}/translations/${key.translations.en.id}/comments`,
          { method: 'POST', body: { text, state: 'NEEDS_RESOLUTION' } }
        );
      }
    );
});
