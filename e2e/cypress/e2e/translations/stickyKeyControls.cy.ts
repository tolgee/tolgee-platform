import { ProjectDTO } from '../../../../webapp/src/service/response.types';
import {
  getTranslationCell,
  translationsBeforeEach,
  visitTranslations,
} from '../../common/translations';
import { waitForGlobalLoading } from '../../common/loading';
import { createKey, deleteProject } from '../../common/apiCalls/common';

const TALL_KEY = 'tall-key';
const SHORT_KEY = 'short-key';
const LONG_TEXT = Array.from(
  { length: 120 },
  (_, i) => `Sentence ${i + 1} of a long source text.`
).join(' ');

describe('Key cell controls in tall rows', () => {
  let project: ProjectDTO = null;

  beforeEach(() => {
    translationsBeforeEach(['en', 'cs']).then((p) => {
      project = p;
      createKey(p.id, TALL_KEY, { en: LONG_TEXT });
      for (let i = 0; i < 8; i++) {
        createKey(p.id, `${SHORT_KEY}-${i}`, { en: `Short ${i}` });
      }
      visitTranslations(p.id);
      waitForGlobalLoading();
    });
  });

  afterEach(() => {
    deleteProject(project.id);
  });

  ['list', 'table'].forEach((view) => {
    it(`keeps the controls of a tall row in the window in ${view} view`, () => {
      cy.viewport(1024, 500);
      if (view === 'table') {
        cy.gcy('translations-view-table-button').click();
      }

      // the editor shows the whole source, which makes the row taller than the window
      getTranslationCell(TALL_KEY, 'cs').click();
      cy.gcy('global-editor').should('be.visible');
      getRow(TALL_KEY).should(($row) =>
        expect($row[0].offsetHeight).to.be.greaterThan(1000)
      );

      // middle of the row: its top is above the window and its bottom below it
      scrollRowTo(TALL_KEY, (rect, win) => rect.top + win.scrollY + 300);
      getRow(TALL_KEY).should(($row) => {
        const rect = $row[0].getBoundingClientRect();
        const win = $row[0].ownerDocument.defaultView;
        expect(rect.top).to.be.lessThan(0);
        expect(rect.bottom).to.be.greaterThan(win.innerHeight);
      });
      getEditButton(TALL_KEY).should(($el) => {
        expect(isInViewport($el[0])).to.be.true;
        expect(getControls($el).style.transform).not.to.eq('');
      });

      // bottom of the row in view: the controls are back in their place
      scrollRowTo(
        TALL_KEY,
        (rect, win) => rect.bottom + win.scrollY - win.innerHeight + 50
      );
      getEditButton(TALL_KEY).should(($el) => {
        expect(isInViewport($el[0])).to.be.true;
        expect(getControls($el).style.transform).to.eq('');
      });
    });
  });

  it('does not move the controls of a short row cut by the window bottom', () => {
    cy.viewport(1024, 500);
    const key = `${SHORT_KEY}-7`;
    getTranslationCell(key, 'cs').trigger('mouseover');

    // the row's top is in view, its bottom below the window
    scrollRowTo(
      key,
      (rect, win) => rect.top + win.scrollY - win.innerHeight + 20
    );
    getRow(key).should(($row) => {
      const rect = $row[0].getBoundingClientRect();
      const win = $row[0].ownerDocument.defaultView;
      expect(rect.top).to.be.lessThan(win.innerHeight);
      expect(rect.bottom).to.be.greaterThan(win.innerHeight);
    });
    getEditButton(key).should(($el) => {
      expect(getControls($el).style.transform).to.eq('');
    });
  });
});

// through the key name: the edited translation cell loses its data-cy-language
function getRow(key: string) {
  return cy
    .contains('[data-cy="translations-key-name"]', new RegExp(`^${key}$`))
    .closest('[data-cy="translations-row"]');
}

function getEditButton(key: string) {
  return getRow(key).findDcy('translations-cell-edit-button');
}

function getControls($el: JQuery<HTMLElement>) {
  return $el.closest('.controlsSmall')[0] as HTMLElement;
}

function scrollRowTo(
  key: string,
  getScrollY: (rect: DOMRect, win: Window) => number
) {
  getRow(key).then(($row) => {
    const win = $row[0].ownerDocument.defaultView;
    win.scrollTo(0, getScrollY($row[0].getBoundingClientRect(), win));
  });
}

function isInViewport(el: HTMLElement) {
  const rect = el.getBoundingClientRect();
  const win = el.ownerDocument.defaultView;
  return rect.top >= 0 && rect.bottom <= win.innerHeight;
}
