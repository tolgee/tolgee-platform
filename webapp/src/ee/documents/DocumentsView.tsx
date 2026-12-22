import { useState } from 'react';
import { T, useTranslate } from '@tolgee/react';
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

export const DocumentsView = () => {
  const project = useProject();
  const { t } = useTranslate();
  const { satisfiesPermission } = useProjectPermissions();
  const { isEnabled } = useEnabledFeatures();
  const featureEnabled = isEnabled('DOCUMENT_TRANSLATION');
  const targetLanguages = useProjectLanguages().filter((l) => !l.base);
  const [page, setPage] = useState(0);
  const [uploadOpen, setUploadOpen] = useState(false);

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
            />
          )}
          emptyPlaceholder={
            <EmptyListMessage loading={documents.isFetching}>
              <T keyName="documents_empty" />
            </EmptyListMessage>
          }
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
