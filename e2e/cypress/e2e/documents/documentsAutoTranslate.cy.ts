import { login } from '../../common/apiCalls/common';
import { documentsTestData } from '../../common/apiCalls/testData/testData';
import { HOST } from '../../common/constants';
import { setFeature } from '../../common/features';
import { waitForGlobalLoading } from '../../common/loading';
import { gcy, visitProjectSettingsAdvanced } from '../../common/shared';
import { E2DocumentUploadDialog } from '../../compounds/documents/E2DocumentUploadDialog';
import { E2DocumentAutoTranslateFields } from '../../compounds/documents/E2DocumentAutoTranslateFields';

describe('Document auto-translation', () => {
  let projectId: number;
  const uploadDialog = new E2DocumentUploadDialog();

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
    uploadDialog.open();
    uploadDialog.attachFile('documents/agreement.docx');
    uploadDialog.openAutoTranslateSection();
    uploadDialog.autoTranslate.languageInput('de').click();
    uploadDialog.submit();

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

  it('warns when the backend skipped auto-translation', () => {
    cy.visit(`${HOST}/projects/${projectId}/documents`);
    cy.intercept('POST', '**/documents?*', (req) =>
      req.continue((res) => {
        res.body.autoTranslationSkippedReason = 'NO_LLM_PROVIDER';
      })
    ).as('upload');
    uploadDialog.open();
    uploadDialog.attachFile('documents/agreement.docx');
    uploadDialog.openAutoTranslateSection();
    uploadDialog.autoTranslate.switchInput().click();
    uploadDialog.submit();

    cy.wait('@upload');
    uploadDialog.skippedAutoTranslationWarning().should('be.visible');
  });

  it('hides auto-translation from a user who cannot machine translate', () => {
    login('documents_e2e_editor');
    cy.visit(`${HOST}/projects/${projectId}/documents`);
    cy.intercept('POST', '**/documents?*').as('upload');
    uploadDialog.open();
    uploadDialog.attachFile('documents/agreement.docx');
    uploadDialog.autoTranslateSection().should('not.exist');
    uploadDialog.submit();

    cy.wait('@upload').then(({ request }) => {
      expect(request.url).to.include('autoTranslate=false');
    });
    gcy('document-row').should('have.length', 1);
  });

  it('keeps the documents settings after reload', () => {
    const fields = new E2DocumentAutoTranslateFields();
    visitProjectSettingsAdvanced(projectId);
    fields.switchInput().should('be.checked');
    fields.languageInput('de').click();
    waitForGlobalLoading();
    fields.switchInput().click();
    waitForGlobalLoading();

    cy.reload();
    fields.switchInput().should('not.be.checked');
    fields.switchInput().click();
    waitForGlobalLoading();
    cy.reload();
    fields.languageInput('cs').should('be.checked');
    fields.languageInput('de').should('not.be.checked');
  });
});
