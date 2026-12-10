import { HOST } from '../../common/constants';
import { login } from '../../common/apiCalls/common';
import { communityStatsData } from '../../common/apiCalls/testData/testData';
import { assertTooltip, gcy } from '../../common/shared';
import { waitForGlobalLoading } from '../../common/loading';

const ALICE = 'alice@community.test';
const BOB = 'bob@community.test';
const CAROL = 'carol@community.test';

const project = { id: 1, name: 'Community Stats Demo' };
const keyRelation = {
  entityClass: 'Key',
  entityId: 1,
  data: { name: 'key-1' },
  relations: {},
  exists: true,
};
const languageRelation = {
  entityClass: 'Language',
  entityId: 1,
  data: { tag: 'cs', name: 'Czech', flagEmoji: '🇨🇿' },
  relations: {},
  exists: true,
};
const translationEdit = {
  revisionId: 1,
  timestamp: Date.now(),
  type: 'SET_TRANSLATIONS',
  project,
  modifiedEntities: {
    Translation: [
      {
        entityClass: 'Translation',
        entityId: 1,
        modifications: { text: { old: 'old', new: 'edited cs text' } },
        relations: { key: keyRelation, language: languageRelation },
      },
    ],
  },
};
const commentEdit = {
  revisionId: 2,
  timestamp: Date.now(),
  type: 'TRANSLATION_COMMENT_EDIT',
  project,
  modifiedEntities: {
    TranslationComment: [
      {
        entityClass: 'TranslationComment',
        entityId: 1,
        modifications: { text: { old: 'old', new: 'edited comment' } },
        relations: {
          language: languageRelation,
          translation: {
            entityClass: 'Translation',
            entityId: 1,
            data: {},
            relations: { key: keyRelation, language: languageRelation },
            exists: true,
          },
        },
      },
    ],
  },
};

describe('Community profile', () => {
  let aliceId: number;
  let carolId: number;
  let demoProjectId: number;

  beforeEach(() => {
    communityStatsData.clean();
    communityStatsData.generateStandard().then((res) => {
      aliceId = res.body.users.find((u) => u.username === ALICE).id;
      carolId = res.body.users.find((u) => u.username === CAROL).id;
      demoProjectId = res.body.projects.find((p) => p.name === project.name).id;
    });
  });

  afterEach(() => {
    communityStatsData.clean();
  });

  const visitProfile = (userId: number) => {
    cy.visit(`${HOST}/users/${userId}`);
    waitForGlobalLoading();
  };

  it("shows another contributor's profile", () => {
    login(BOB, 'admin');
    visitProfile(aliceId);
    gcy('community-profile-identity').should('contain', 'Alice Adams');
    gcy('community-profile-totals').should('be.visible');
    gcy('community-profile-calendar').should('be.visible');
    gcy('community-profile-project').should('contain', 'Community Stats Demo');
    gcy('community-profile-project')
      .should('have.attr', 'href')
      .and('match', /^\/projects\/\d+\/community$/);
    gcy('community-profile-activity-item').should('have.length.at.least', 1);
    gcy('community-profile-avatar-edit').should('not.exist');
    gcy('community-contributor-card-flag').should('have.length.at.least', 1);
    gcy('community-language-flag-more').should('not.exist');
  });

  it('shows the first five languages and the rest as +N', () => {
    login(BOB, 'admin');
    const tags = ['cs', 'de', 'fr', 'es', 'it', 'pl', 'nl'];
    cy.intercept('GET', '**/community-profile*', (req) =>
      req.continue((res) => {
        res.body.languages = tags.map((tag) => ({
          ...res.body.languages[0],
          tag,
          name: `Language ${tag}`,
        }));
      })
    );
    visitProfile(aliceId);
    gcy('community-contributor-card-flag').should('have.length', 5);
    gcy('community-language-flag-more')
      .should('contain', '+2')
      .trigger('mouseover');
    assertTooltip('Language pl, Language nl');
  });

  it('lets the owner edit their own profile', () => {
    login(ALICE, 'admin');
    visitProfile(aliceId);
    gcy('community-profile-identity').should('contain', 'Alice Adams');
    gcy('community-profile-avatar-edit').should('exist');
    gcy('community-profile-private').should('not.exist');
  });

  it('renders translation edits and comment edits in the feed', () => {
    login(BOB, 'admin');
    cy.intercept('GET', '**/community-activity*', {
      body: {
        _embedded: { activities: [translationEdit, commentEdit] },
        page: { size: 20, totalElements: 2, totalPages: 1, number: 0 },
      },
    });
    visitProfile(aliceId);
    gcy('community-profile-activity-item').should('have.length', 2);
    gcy('community-profile-activity-text')
      .first()
      .should('contain', 'edited cs text');
    gcy('community-profile-activity-text')
      .last()
      .should('contain', 'edited comment');
  });

  it('keeps browser back and forward working', () => {
    login(BOB, 'admin');
    cy.visit(`${HOST}/projects/${demoProjectId}/community/contributors`);
    waitForGlobalLoading();
    gcy('community-contributor-card').first().click();
    gcy('community-profile-identity').should('be.visible');
    cy.go('back');
    cy.location('pathname').should('match', /\/community\/contributors$/);
    gcy('community-contributors-page').should('be.visible');
    gcy('community-profile-page').should('not.exist');
    cy.go('forward');
    gcy('community-profile-identity').should('be.visible');
  });

  it('shows an unavailable state for an unknown user', () => {
    login(BOB, 'admin');
    visitProfile(999999999);
    gcy('community-profile-unavailable').should('be.visible');
  });

  it('shows an unavailable state for a user without public contributions', () => {
    login(BOB, 'admin');
    visitProfile(carolId);
    gcy('community-profile-unavailable').should('be.visible');
  });
});
