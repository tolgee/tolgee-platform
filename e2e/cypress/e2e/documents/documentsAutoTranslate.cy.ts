import 'cypress-file-upload';
import { login } from '../../common/apiCalls/common';
import { documentsTestData } from '../../common/apiCalls/testData/testData';
import { HOST } from '../../common/constants';
import { setFeature } from '../../common/features';
import { waitForGlobalLoading } from '../../common/loading';
import {
  gcy,
  gcyAdvanced,
  visitProjectSettingsAdvanced,
} from '../../common/shared';

describe('Document auto-translation', () => {
  let projectId: number;

  beforeEach(() => {
    setFeature('DOCUMENT_TRANSLATION', true);
    documentsTestData.clean();
    documentsTestData.generateStandard().then((res) => {
      projectId = res.body.projects[0].id;
      login('documents_e2e_user');
    });
  });

  afterEach(() => {
    documentsTestData.clean();
    setFeature('DOCUMENT_TRANSLATION', false);
  });

  it('auto-translates an uploaded document into the selected language', () => {
    cy.visit(`${HOST}/projects/${projectId}/documents`);
    cy.intercept('POST', '**/documents?*').as('upload');
    gcy('global-plus-button').click();
    gcy('document-upload-dialog')
      .find('input[type="file"]')
      .attachFile('documents/agreement.docx', { subjectType: 'input' });
    gcy('document-upload-auto-translate-summary').click();
    gcyAdvanced({ value: 'document-auto-translate-language', language: 'de' })
      .find('input')
      .click();
    gcy('document-upload-submit').click();

    cy.wait('@upload').then(({ request, response }) => {
      expect(request.url).to.include('autoTranslate=true');
      expect(request.url).to.include('autoTranslateLanguageTags=cs');
      expect(request.url).not.to.include('autoTranslateLanguageTags=de');
      expect(response.body.aiTranslationJob).to.exist;
    });
    gcy('batch-operation-dialog-end-status', { timeout: 60_000 }).should(
      'be.visible'
    );
    gcy('batch-operation-dialog-ok').click();
    gcy('document-row').should('have.length', 1);
  });

  it('keeps the documents settings after reload', () => {
    visitProjectSettingsAdvanced(projectId);
    gcy('document-auto-translate-switch').find('input').should('be.checked');
    gcyAdvanced({ value: 'document-auto-translate-language', language: 'de' })
      .find('input')
      .click();
    waitForGlobalLoading();
    gcy('document-auto-translate-switch').find('input').click();
    waitForGlobalLoading();

    cy.reload();
    gcy('document-auto-translate-switch')
      .find('input')
      .should('not.be.checked');
    gcy('document-auto-translate-switch').find('input').click();
    waitForGlobalLoading();
    cy.reload();
    gcyAdvanced({ value: 'document-auto-translate-language', language: 'cs' })
      .find('input')
      .should('be.checked');
    gcyAdvanced({ value: 'document-auto-translate-language', language: 'de' })
      .find('input')
      .should('not.be.checked');
  });
});
