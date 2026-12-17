import { ProjectDTO } from '../../../../webapp/src/service/response.types';
import {
  getTranslationCell,
  translationsBeforeEach,
  visitTranslations,
} from '../../common/translations';
import { waitForGlobalLoading } from '../../common/loading';
import { createKey, deleteProject } from '../../common/apiCalls/common';

const KEY = 'long-source';
const FIRST_KEY = 'first-key';
const PLACEHOLDERS_KEY = 'many-placeholders';
const MANY_PLACEHOLDERS = Array.from(
  { length: 200 },
  (_, i) => `{placeholder${i}}`
).join(' ');
const LONG_TEXT = Array.from(
  { length: 30 },
  (_, i) => `Sentence ${i + 1} of a long source text.`
).join(' ');

describe('Long source text', () => {
  let project: ProjectDTO = null;

  beforeEach(() => {
    translationsBeforeEach(['en', 'cs']).then((p) => {
      project = p;
      createKey(p.id, FIRST_KEY, { en: 'First' });
      createKey(p.id, KEY, { en: LONG_TEXT });
      createKey(p.id, PLACEHOLDERS_KEY, { en: MANY_PLACEHOLDERS });
      for (let i = 0; i < 8; i++) {
        createKey(p.id, `short-${i}`, { en: `Short ${i}` });
      }
      visitTranslations(p.id);
      waitForGlobalLoading();
    });
  });

  afterEach(() => {
    deleteProject(project.id);
  });

  ['list', 'table'].forEach((view) => {
    it(`shows the whole source while editing the target in ${view} view`, () => {
      cy.viewport(1024, 500);
      if (view === 'table') {
        cy.gcy('translations-view-table-button').click();
      }
      getSourceText().should(($el) => expect(isClamped($el[0])).to.be.true);

      // open the editor with the cell low on the screen, as a user scrolling down would
      getTranslationCell(KEY, 'cs').then(($el) => {
        const win = $el[0].ownerDocument.defaultView;
        win.scrollTo(0, $el[0].getBoundingClientRect().top + win.scrollY - 300);
      });
      getTranslationCell(KEY, 'cs').click({ scrollBehavior: false });
      cy.gcy('global-editor').should('be.visible');

      getSourceText().should(($el) => expect(isClamped($el[0])).to.be.false);
      cy.gcy('translations-cell-main-action-button').should(
        ($el) => expect(isInViewport($el[0])).to.be.true
      );
    });
  });

  it('shows the save button below a long list of missing placeholders', () => {
    cy.viewport(1024, 500);
    getTranslationCell(PLACEHOLDERS_KEY, 'cs').click();
    cy.gcy('translations-cell-main-action-button').should(
      ($el) => expect(isInViewport($el[0])).to.be.true
    );
  });

  it('does not scroll back when the user scrolls away from the editor', () => {
    cy.viewport(1024, 1000);
    getTranslationCell(FIRST_KEY, 'cs').click({ scrollBehavior: false });
    cy.gcy('global-editor').should('be.visible');
    cy.wait(1500);

    cy.window().then((win) => win.scrollTo(0, 500));
    cy.wait(1500);

    cy.window().its('scrollY').should('be.greaterThan', 450);
  });
});

function getSourceText() {
  return getTranslationCell(KEY, 'en').findDcy('limited-height-text').first();
}

function isClamped(el: HTMLElement) {
  return el.scrollHeight - el.clientHeight > 2;
}

function isInViewport(el: HTMLElement) {
  const rect = el.getBoundingClientRect();
  const win = el.ownerDocument.defaultView;
  return rect.top >= 0 && rect.bottom <= win.innerHeight;
}
