import {
  login,
  uploadDocument,
  v2apiFetch,
} from '../../common/apiCalls/common';
import { documentsTestData } from '../../common/apiCalls/testData/testData';
import { HOST } from '../../common/constants';
import { setFeature } from '../../common/features';
import { waitForGlobalLoading } from '../../common/loading';
import { gcy, gcyAdvanced } from '../../common/shared';

describe('Document download', () => {
  let projectId: number;
  let documentIds: string[];

  beforeEach(() => {
    setFeature('DOCUMENT_TRANSLATION', true);
    documentsTestData.clean();
    documentsTestData.generateStandard().then((res) => {
      projectId = res.body.projects[0].id;
      login('documents_e2e_user');
    });
    cy.then(() => {
      uploadDocument(projectId, 'documents/agreement.docx', 'agreement.docx');
      uploadDocument(projectId, 'documents/agreement.docx', 'contract.docx');
      v2apiFetch(`projects/${projectId}/documents?sort=name`).then((r) => {
        documentIds = r.body._embedded.documents.map((d) => String(d.id));
      });
    });
    cy.intercept('GET', '**/documents/export-zip*').as('exportZip');
  });

  afterEach(() => {
    documentsTestData.clean();
    setFeature('DOCUMENT_TRANSLATION', false);
  });

  const expectListedBefore = (first: DataCy.Value, second: DataCy.Value) =>
    gcy(first).then(([firstElement]) =>
      gcy(second).then(([secondElement]) =>
        expect(firstElement.compareDocumentPosition(secondElement)).to.eq(
          Node.DOCUMENT_POSITION_FOLLOWING
        )
      )
    );

  const waitForZip = () =>
    cy.wait('@exportZip').then(({ request, response }) => {
      expect(response.statusCode).to.eq(200);
      expect(response.headers['content-type']).to.include('zip');
      const languageTags = [request.query.languageTags].flat().sort();
      return { ...request.query, languageTags };
    });

  it('downloads from the document view menu', () => {
    cy.visit(`${HOST}/projects/${projectId}/documents/${documentIds[0]}`);
    waitForGlobalLoading();
    gcy('document-download-button').click();

    gcy('document-download-format-docx').should('be.visible');
    gcy('document-download-format-pdf').should('be.visible');
    gcy('document-download-format-both').should('be.visible');
    expectListedBefore(
      'document-download-selected-languages',
      'document-download-all-languages'
    );
    ['en', 'cs', 'de'].forEach((language) =>
      gcyAdvanced({ value: 'document-download-item', language }).should(
        'be.visible'
      )
    );

    gcy('document-download-all-languages').click();
    waitForZip().should('deep.equal', {
      documentIds: documentIds[0],
      languageTags: ['cs', 'de', 'en'],
      formats: 'DOCX',
    });
  });

  it('downloads both formats of the selected languages as a ZIP', () => {
    cy.visit(`${HOST}/projects/${projectId}/documents/${documentIds[0]}`);
    waitForGlobalLoading();
    gcy('document-download-button').click();
    gcy('document-download-format-both').click();
    gcy('document-download-selected-languages').click();

    // e2e has no Gotenberg, so only the request is asserted
    cy.wait('@exportZip')
      .its('request.query')
      .should('deep.equal', {
        documentIds: documentIds[0],
        languageTags: ['en', 'cs'],
        formats: ['DOCX', 'PDF'],
      });
  });

  it('downloads selected documents and all documents from the list', () => {
    cy.visit(`${HOST}/projects/${projectId}/documents`);
    gcy('document-row').should('have.length', 2);
    gcy('documents-download-bar').should('not.exist');
    gcy('document-row-checkbox').eq(0).click();
    gcy('document-row-checkbox').eq(1).click();
    gcy('documents-download-bar').should('be.visible');

    gcy('documents-download-zip').click();
    waitForZip().should('deep.equal', {
      documentIds,
      languageTags: ['cs', 'de', 'en'],
      formats: 'DOCX',
    });

    gcy('documents-download-all').click();
    waitForZip().should('deep.equal', {
      languageTags: ['cs', 'de', 'en'],
      formats: 'DOCX',
    });
  });
});
