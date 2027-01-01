import {
  getGlossaryByNameFromOrganizationData,
  getProjectByNameFromTestData,
  glossaryTestData,
} from '../../common/apiCalls/testData/testData';
import { login, v2apiFetch } from '../../common/apiCalls/common';
import { getTranslationEditor } from '../../common/translations';
import { gcy, gcyAdvanced } from '../../common/shared';
import { E2TranslationsView } from '../../compounds/E2TranslationsView';
import { waitForGlobalLoading } from '../../common/loading';

describe('Glossary panel', () => {
  let projectId: number;
  let organizationId: number;
  let emptyGlossaryId: number;

  beforeEach(() => {
    glossaryTestData.clean();
    glossaryTestData.generateStandard().then((res) => {
      projectId = getProjectByNameFromTestData(res.body, 'TheProject').id;
      const organization = res.body.organizations.find((o) =>
        o.glossaries.some((g) => g.name === 'Empty Glossary')
      );
      organizationId = organization.id;
      emptyGlossaryId = getGlossaryByNameFromOrganizationData(
        organization,
        'Empty Glossary'
      ).id;
    });
  });

  afterEach(() => {
    glossaryTestData.clean();
  });

  it('Shows glossary terms in the panel when editing non-default translation', () => {
    login('Owner');
    const view = new E2TranslationsView();
    view.visit(projectId);

    view.getTranslationCell('key_with_term', 'fr').click();

    gcyAdvanced({
      value: 'translation-panel-toggle',
      id: 'glossaries',
    }).click();

    gcy('glossary-panel-container').should('exist');
    gcy('glossary-term-preview-container').should('exist');
    gcy('glossary-term-preview-source-text').should('contain.text', 'Term');
    view.closeTranslationEdit();

    view.getTranslationCell('key_without_term', 'fr').click();
    gcy('glossary-panel-container-empty').should('exist');
    gcy('glossary-term-preview-container').should('not.exist');
    view.closeTranslationEdit();
  });

  describe('Inline editing', () => {
    it('Adds a new translation for a term via panel preview', () => {
      login('Owner');
      const view = new E2TranslationsView();
      view.visit(projectId);

      view.getTranslationCell('key_with_term', 'fr').click();
      const panel = view.openGlossaryPanel();

      panel.inlineEditTermPreview('Term', 'Terme');

      // Verify the translation was saved
      gcy('glossary-term-preview-target-text').should('contain.text', 'Terme');
    });

    it('Edits an existing glossary translation via panel preview', () => {
      login('Owner');
      const view = new E2TranslationsView();
      view.visit(projectId);

      view.getTranslationCell('key_with_term', 'fr').click();
      const panel = view.openGlossaryPanel();

      panel.inlineEditTermPreview('Term', 'Terme initial');
      gcy('glossary-term-preview-target-text').should(
        'contain.text',
        'Terme initial'
      );

      panel.inlineEditTermPreview('Term', 'Terme modifié', 'Terme initial');

      gcy('glossary-term-preview-target-text').should(
        'contain.text',
        'Terme modifié'
      );
    });

    it('Saves translation via Enter key', () => {
      login('Owner');
      const view = new E2TranslationsView();
      view.visit(projectId);

      view.getTranslationCell('key_with_term', 'fr').click();
      const panel = view.openGlossaryPanel();
      panel.hoverOnTermPreview('Term');

      gcy('glossary-term-preview-edit-button').click();
      gcy('glossary-term-preview-edit-input')
        .find('input')
        .type('Terme avec Enter{enter}');
      waitForGlobalLoading();

      gcy('glossary-term-preview-target-text').should(
        'contain.text',
        'Terme avec Enter'
      );
    });

    it('Cancels editing via cancel button', () => {
      login('Owner');
      const view = new E2TranslationsView();
      view.visit(projectId);

      view.getTranslationCell('key_with_term', 'fr').click();
      const panel = view.openGlossaryPanel();

      panel.inlineEditTermPreview('Term', 'This should be left untouched');

      panel.hoverOnTermPreview('Term');
      gcy('glossary-term-preview-edit-button').click();
      gcy('glossary-term-preview-edit-input')
        .find('input')
        .type('This should be cancelled');

      gcy('glossary-term-preview-cancel-button').click();

      gcy('glossary-term-preview-edit-input').should('not.exist');

      gcy('glossary-term-preview-target-text').should(
        'contain.text',
        'This should be left untouched'
      );
    });

    it('Cancels editing via Escape key', () => {
      login('Owner');
      const view = new E2TranslationsView();
      view.visit(projectId);

      view.getTranslationCell('key_with_term', 'fr').click();
      const panel = view.openGlossaryPanel();

      panel.inlineEditTermPreview('Term', 'This should be left untouched');

      panel.hoverOnTermPreview('Term');
      gcy('glossary-term-preview-edit-button').click();
      gcy('glossary-term-preview-edit-input')
        .find('input')
        .type('This should be cancelled{esc}');

      gcy('glossary-term-preview-edit-input').should('not.exist');

      gcy('glossary-term-preview-target-text').should(
        'contain.text',
        'This should be left untouched'
      );
    });
  });

  describe('Glossary name', () => {
    it('Shows the glossary name when the project has multiple glossaries', () => {
      login('Owner');
      const view = new E2TranslationsView();
      view.visit(projectId);

      view.getTranslationCell('key_with_term', 'en').click();
      const panel = view.openGlossaryPanel();

      gcy('glossary-term-preview-glossary-name').should(
        'contain.text',
        'Test Glossary'
      );

      panel.hoverOnTermPreview('Term');
      gcy('glossary-term-preview-glossary-name').should('have.length', 2);
    });

    it('Hides the glossary name when the project has a single glossary', () => {
      login('Owner').then(() =>
        v2apiFetch(
          `organizations/${organizationId}/glossaries/${emptyGlossaryId}`,
          {
            method: 'PUT',
            body: {
              name: 'Empty Glossary',
              baseLanguageTag: 'cs',
              assignedProjectIds: [],
            },
          }
        )
      );
      cy.intercept('GET', '**/v2/projects/*/glossaries').as(
        'projectGlossaries'
      );
      const view = new E2TranslationsView();
      view.visit(projectId);

      view.getTranslationCell('key_with_term', 'en').click();
      view.openGlossaryPanel();
      cy.wait('@projectGlossaries');

      gcy('glossary-term-preview-container').should('exist');
      gcy('glossary-term-preview-glossary-name').should('not.exist');
    });
  });

  describe('Inserting a term', () => {
    it('Inserts the term at the cursor of a cell opened after another one', () => {
      login('Owner');
      const view = new E2TranslationsView();
      view.visit(projectId);

      view.getTranslationCell('key_without_term', 'en').click();
      view.getTranslationCell('key_with_term', 'en').click();
      const panel = view.openGlossaryPanel();

      // {moveToStart} only moves the DOM selection, which CodeMirror picks up later and can overwrite.
      getTranslationEditor().type('{home}');
      panel.getTermPreview('Term').click();

      getTranslationEditor().should(
        'have.text',
        'TermThis is a Term that should be highlighted'
      );
    });

    it('Inserts the term once on double click', () => {
      login('Owner');
      const view = new E2TranslationsView();
      view.visit(projectId);

      view.getTranslationCell('key_with_term', 'en').click();
      const panel = view.openGlossaryPanel();

      panel.getTermPreview('Term').dblclick();

      getTranslationEditor().should(
        'have.text',
        'This is a Term that should be highlightedTerm'
      );
    });
  });
});
