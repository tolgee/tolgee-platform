import { useState } from 'react';
import { Alert, Box, Button } from '@mui/material';
import { T } from '@tolgee/react';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { downloadResponseAsFile } from 'tg.fixtures/downloadResponseAsFile';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { useTranslationsActions } from 'tg.views/projects/translations/context/TranslationsContext';
import { components } from 'tg.service/apiSchema.generated';
import { DocumentUploadDialog } from 'tg.ee.module/documents/DocumentUploadDialog';

type DocumentModel = components['schemas']['DocumentModel'];

export const PdfBanner = ({
  projectId,
  document,
}: {
  projectId: number;
  document: DocumentModel;
}) => {
  const { satisfiesPermission } = useProjectPermissions();
  const [replaceOpen, setReplaceOpen] = useState(false);
  const { refetchTranslations } = useTranslationsActions();
  const downloadLoadable = useApiMutation({
    url: '/v2/projects/{projectId}/documents/{documentId}/converted-docx',
    method: 'get',
    fetchOptions: { rawResponse: true },
  });

  const handleDownload = () =>
    downloadLoadable.mutate(
      { path: { projectId, documentId: document.id } },
      {
        onSuccess: (response) =>
          downloadResponseAsFile(
            response as unknown as Response,
            `${document.name}.docx`
          ),
      }
    );

  return (
    <Alert
      severity="info"
      sx={{ mb: 1 }}
      data-cy="document-pdf-banner"
      action={
        <Box display="flex" gap={1}>
          {satisfiesPermission('translations.view') && (
            <Button
              size="small"
              color="inherit"
              onClick={handleDownload}
              disabled={downloadLoadable.isLoading}
              data-cy="document-pdf-download-docx"
            >
              <T keyName="document_pdf_download_docx" />
            </Button>
          )}
          {satisfiesPermission('keys.create') &&
            satisfiesPermission('keys.delete') && (
              <Button
                size="small"
                color="inherit"
                onClick={() => setReplaceOpen(true)}
                data-cy="document-pdf-replace"
              >
                <T keyName="document_pdf_replace" />
              </Button>
            )}
        </Box>
      }
    >
      <T keyName="document_pdf_banner" />
      {replaceOpen && (
        <DocumentUploadDialog
          projectId={projectId}
          replaceDocumentId={document.id}
          onClose={() => setReplaceOpen(false)}
          onUploaded={() => refetchTranslations()}
        />
      )}
    </Alert>
  );
};
