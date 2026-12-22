import { useState } from 'react';
import { Button } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Download01 } from '@untitled-ui/icons-react';
import { BaseProjectView } from 'tg.views/projects/BaseProjectView';
import { LINKS, PARAMS } from 'tg.constants/links';
import { useProject } from 'tg.hooks/useProject';
import { useProjectLanguages } from 'tg.hooks/useProjectLanguages';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { PaginatedHateoasList } from 'tg.component/common/list/PaginatedHateoasList';
import { EmptyListMessage } from 'tg.component/common/EmptyListMessage';
import { useEnabledFeatures } from 'tg.globalContext/helpers';
import { DisabledFeatureBanner } from 'tg.component/common/DisabledFeatureBanner';
import { DocumentUploadDialog } from 'tg.ee.module/documents/DocumentUploadDialog';
import { DocumentRow } from 'tg.ee.module/documents/DocumentRow';
import { DocumentsDownloadBar } from 'tg.ee.module/documents/DocumentsDownloadBar';
import { useDocumentDownload } from 'tg.ee.module/documents/useDocumentDownload';

export const DocumentsView = () => {
  const project = useProject();
  const { t } = useTranslate();
  const { satisfiesPermission, satisfiesLanguageAccess } =
    useProjectPermissions();
  const { isEnabled } = useEnabledFeatures();
  const featureEnabled = isEnabled('DOCUMENT_TRANSLATION');
  const projectLanguages = useProjectLanguages();
  const targetLanguages = projectLanguages.filter((l) => !l.base);
  const viewableLanguages = projectLanguages.filter((l) =>
    satisfiesLanguageAccess('translations.view', l.id)
  );
  const [page, setPage] = useState(0);
  const [uploadOpen, setUploadOpen] = useState(false);
  const [selection, setSelection] = useState<number[]>([]);
  const downloadAll = useDocumentDownload(project.id);

  const toggleSelect = (documentId: number) =>
    setSelection((s) =>
      s.includes(documentId)
        ? s.filter((id) => id !== documentId)
        : [...s, documentId]
    );

  const documents = useApiQuery({
    url: '/v2/projects/{projectId}/documents',
    method: 'get',
    path: { projectId: project.id },
    query: { page, size: 20, sort: ['name'] },
    options: { enabled: featureEnabled, keepPreviousData: true },
  });

  const canUpload = satisfiesPermission('keys.create');

  return (
    <BaseProjectView
      windowTitle={t('documents_title')}
      title={t('documents_title')}
      navigation={[
        [
          t('documents_title'),
          LINKS.PROJECT_DOCUMENTS.build({ [PARAMS.PROJECT_ID]: project.id }),
        ],
      ]}
      onAdd={
        featureEnabled && canUpload ? () => setUploadOpen(true) : undefined
      }
      addLabel={t('document_upload_button')}
      customButtons={
        featureEnabled &&
        documents.data?.page?.totalElements &&
        viewableLanguages.length > 0
          ? [
              <Button
                key="download-all"
                variant="outlined"
                color="primary"
                startIcon={<Download01 width={18} height={18} />}
                disabled={downloadAll.isLoading}
                onClick={() =>
                  downloadAll.download({
                    languageTags: viewableLanguages.map((l) => l.tag),
                    format: 'DOCX',
                    zip: true,
                  })
                }
                data-cy="documents-download-all"
              >
                <T keyName="documents_download_all" />
              </Button>,
            ]
          : undefined
      }
      maxWidth="wide"
    >
      {!featureEnabled ? (
        <DisabledFeatureBanner />
      ) : (
        <PaginatedHateoasList
          loadable={documents}
          onPageChange={setPage}
          renderItem={(document) => (
            <DocumentRow
              document={document}
              projectId={project.id}
              languages={targetLanguages}
              selected={selection.includes(document.id)}
              onToggleSelect={() => toggleSelect(document.id)}
              onDeleted={() =>
                setSelection((s) => s.filter((id) => id !== document.id))
              }
            />
          )}
          emptyPlaceholder={
            <EmptyListMessage loading={documents.isFetching}>
              <T keyName="documents_empty" />
            </EmptyListMessage>
          }
        />
      )}
      {featureEnabled && selection.length > 0 && (
        <DocumentsDownloadBar
          projectId={project.id}
          documentIds={selection}
          languages={viewableLanguages}
        />
      )}
      {uploadOpen && (
        <DocumentUploadDialog
          projectId={project.id}
          onClose={() => setUploadOpen(false)}
        />
      )}
    </BaseProjectView>
  );
};
