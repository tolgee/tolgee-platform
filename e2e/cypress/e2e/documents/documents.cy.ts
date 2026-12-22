import { login, uploadDocument } from '../../common/apiCalls/common';
import { documentsTestData } from '../../common/apiCalls/testData/testData';
import { HOST } from '../../common/constants';
import { setFeature } from '../../common/features';
import { waitForGlobalLoading } from '../../common/loading';
import { gcy, gcyAdvanced } from '../../common/shared';
import { openBatchOperationMenu } from '../../common/batchOperations';
import { getTranslationEditor } from '../../common/translations';
import { E2DocumentUploadDialog } from '../../compounds/documents/E2DocumentUploadDialog';

describe('Document translation', () => {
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

  it('uploads, translates and downloads a document', () => {
    cy.visit(`${HOST}/projects/${projectId}/documents`);
    uploadDialog.open();
    uploadDialog.attachFile('documents/agreement.docx');
    uploadDialog.openAutoTranslateSection();
    uploadDialog.autoTranslate.switchInput().click();
    uploadDialog.submit();
    gcy('document-upload-dialog').should('not.exist');
    gcy('document-row').should('have.length', 1);

    gcy('document-row-name').click();
    gcy('document-title').should('be.visible');
    waitForGlobalLoading();
    gcy('document-preview').should('be.visible');
    // e2e has no Gotenberg, so the preview shows its fallback
    gcy('document-preview-error').should('be.visible');

    gcy('translations-key-name').should('not.exist');
    gcyAdvanced({
      value: 'translations-table-cell-translation',
      lang: 'en',
    }).should('have.length', 3);
    gcyAdvanced({ value: 'translations-table-cell-translation', lang: 'en' })
      .first()
      .within(() => {
        gcy('document-block-label').should('be.visible');
        gcy('translations-row-checkbox').click();
      });
    openBatchOperationMenu();
    gcyAdvanced({ value: 'batch-select-item', id: 'machine_translate' }).should(
      'be.visible'
    );
    gcyAdvanced({ value: 'batch-select-item', id: 'delete' }).should(
      'not.exist'
    );
    gcyAdvanced({
      value: 'batch-select-item',
      id: 'export_translations',
    }).should('not.exist');
    cy.focused().type('{esc}');

    gcyAdvanced({ value: 'translations-table-cell-translation', lang: 'cs' })
      .first()
      .click();
    gcy('global-editor').should('be.visible');
    getTranslationEditor().type('Smlouva o zpracování dat');
    gcy('translations-cell-main-action-button').click();
    waitForGlobalLoading();
    gcyAdvanced({ value: 'translations-table-cell-translation', lang: 'cs' })
      .first()
      .should('contain', 'Smlouva o zpracování dat');

    cy.intercept('GET', '**/documents/*/export*').as('export');
    gcy('document-download-button').click();
    gcyAdvanced({ value: 'document-download-item', language: 'cs' }).click();
    cy.wait('@export').then(({ request, response }) => {
      expect(request.query).to.include({ languageTag: 'cs', format: 'DOCX' });
      expect(response.statusCode).to.eq(200);
    });
  });

  it('uploads a file with the same name as a new version', () => {
    uploadDocument(projectId, 'documents/agreement.docx', 'agreement.docx');
    cy.visit(`${HOST}/projects/${projectId}/documents`);
    gcy('document-row').should('have.length', 1);

    cy.intercept('POST', '**/documents?*').as('upload');
    uploadDialog.open();
    uploadDialog.attachFile('documents/agreement.docx');
    uploadDialog.openAutoTranslateSection();
    uploadDialog.autoTranslate.switchInput().click();
    uploadDialog.submit();
    cy.wait('@upload').its('response.body.version').should('eq', 2);
    gcy('document-upload-dialog').should('not.exist');
    gcy('document-row').should('have.length', 1);
  });
});
