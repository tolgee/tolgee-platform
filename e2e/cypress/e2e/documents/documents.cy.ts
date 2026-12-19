import 'cypress-file-upload';
import { login } from '../../common/apiCalls/common';
import { documentsTestData } from '../../common/apiCalls/testData/testData';
import { HOST } from '../../common/constants';
import { setFeature } from '../../common/features';
import { waitForGlobalLoading } from '../../common/loading';
import { gcy, gcyAdvanced } from '../../common/shared';
import { getTranslationEditor } from '../../common/translations';

describe('Document translation', () => {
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

  it('uploads, translates and downloads a document', () => {
    cy.visit(`${HOST}/projects/${projectId}/documents`);
    gcy('global-plus-button').click();
    gcy('document-upload-dialog')
      .find('input[type="file"]')
      .attachFile('documents/agreement.docx', { subjectType: 'input' });
    gcy('document-upload-submit').click();
    gcy('document-upload-dialog').should('not.exist');
    gcy('document-row').should('have.length', 1);

    gcy('document-row-name').click();
    gcy('document-title').should('be.visible');
    waitForGlobalLoading();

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
    gcyAdvanced({
      value: 'document-download-item',
      language: 'cs',
      format: 'DOCX',
    }).click();
    cy.wait('@export').its('response.statusCode').should('eq', 200);
  });
});
