import { useEffect, useState } from 'react';
import { Alert, Box, Button, Chip, styled, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { useRouteMatch } from 'react-router-dom';
import { Eye } from '@untitled-ui/icons-react';

import { LINKS, PARAMS } from 'tg.constants/links';
import { useProject } from 'tg.hooks/useProject';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { downloadResponseAsFile } from 'tg.fixtures/downloadResponseAsFile';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { EmptyListMessage } from 'tg.component/common/EmptyListMessage';
import { BaseProjectView } from 'tg.views/projects/BaseProjectView';
import {
  TranslationsContextProvider,
  useTranslationsActions,
  useTranslationsSelector,
} from 'tg.views/projects/translations/context/TranslationsContext';
import { HeaderNsContext } from 'tg.views/projects/translations/context/HeaderNsContext';
import { TranslationsHeader } from 'tg.views/projects/translations/TranslationHeader/TranslationsHeader';
import { TranslationsList } from 'tg.views/projects/translations/TranslationsList/TranslationsList';
import { FloatingToolsPanel } from 'tg.views/projects/translations/ToolsPanel/FloatingToolsPanel';
import { TranslationsToolbar } from 'tg.views/projects/translations/TranslationsToolbar';
import { BatchOperationsChangeIndicator } from 'tg.views/projects/translations/BatchOperations/BatchOperationsChangeIndicator';
import { useTranslationsShortcuts } from 'tg.views/projects/translations/context/shortcuts/useTranslationsShortcuts';
import { useAiReviewFeatureEnabled, useQaChecksEnabled } from 'tg.ee';
import { HideObserver } from 'tg.component/layout/TopBar/HideObserver';
import { components } from 'tg.service/apiSchema.generated';
import { useConfig } from 'tg.globalContext/helpers';
import { Stars } from 'tg.component/CustomIcons';

import { DocumentExportMenu } from './DocumentExportMenu';
import { DocumentPreview } from './DocumentPreview';
import { DocumentUploadDialog } from './DocumentUploadDialog';
import { DocumentAiTranslateDialog } from './DocumentAiTranslateDialog';

type DocumentModel = components['schemas']['DocumentModel'];

const StyledColumns = styled('div')`
  display: grid;
  grid-template-columns: 1fr auto auto;
  align-items: start;
`;

const PdfBanner = ({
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

const DocumentContent = ({ document }: { document: DocumentModel }) => {
  const project = useProject();
  const { t } = useTranslate();
  const [previewOpen, setPreviewOpen] = useState(true);
  const [previewWide, setPreviewWide] = useState(false);
  const [aiTranslateOpen, setAiTranslateOpen] = useState(false);
  const { onKey } = useTranslationsShortcuts();
  const { refetchTranslations, selectionClear } = useTranslationsActions();
  const { satisfiesPermission } = useProjectPermissions();
  const config = useConfig();
  const canAiTranslate =
    config.llm.enabled && satisfiesPermission('translations.batch-machine');

  const translations = useTranslationsSelector((c) => c.translations);
  const selection = useTranslationsSelector((c) => c.selection);
  const isLoading = useTranslationsSelector((c) => c.isLoading || c.isFetching);
  const sidePanelWidth = useTranslationsSelector(
    (c) => c.layout.sidePanelWidth
  );
  const mainContentWidth = useTranslationsSelector(
    (c) => c.layout.mainContentWidth
  );
  const previewWidth = !previewOpen
    ? 0
    : previewWide
    ? Math.max(420, mainContentWidth * 0.6)
    : Math.min(640, Math.max(420, mainContentWidth * 0.4));

  useEffect(() => {
    window.document.body?.addEventListener('keydown', onKey);
    return () => window.document.body?.removeEventListener('keydown', onKey);
  }, [onKey]);

  const documentsLink = LINKS.PROJECT_DOCUMENTS.build({
    [PARAMS.PROJECT_ID]: project.id,
  });

  return (
    <BaseProjectView
      windowTitle={document.name}
      navigation={[
        [t('documents_title'), documentsLink],
        [
          document.name,
          LINKS.PROJECT_DOCUMENT.build({
            [PARAMS.PROJECT_ID]: project.id,
            [PARAMS.DOCUMENT_ID]: document.id,
          }),
        ],
      ]}
      wrapperProps={{ style: { paddingBottom: 0, paddingTop: '3px' } }}
    >
      {document.format === 'PDF' && (
        <PdfBanner projectId={project.id} document={document} />
      )}
      <BatchOperationsChangeIndicator />
      <TranslationsHeader
        title={
          <Box
            display="flex"
            alignItems="center"
            gap={1}
            height="100%"
            px={0.5}
          >
            <Typography variant="h6" data-cy="document-title">
              {document.name}
            </Typography>
            <Chip size="small" label={document.format} />
            <Typography variant="body2" color="text.secondary" sx={{ flex: 1 }}>
              <T
                keyName="document_version_and_segments"
                params={{
                  version: document.version,
                  count: document.segmentCount,
                }}
              />
            </Typography>
            {!previewOpen && (
              <Button
                size="small"
                startIcon={<Eye width={18} height={18} />}
                onClick={() => setPreviewOpen(true)}
                data-cy="document-preview-show"
              >
                <T keyName="document_preview_show" />
              </Button>
            )}
            {canAiTranslate && (
              <Button
                size="small"
                startIcon={<Stars width={18} height={18} />}
                onClick={() => setAiTranslateOpen(true)}
                data-cy="document-ai-translate-button"
              >
                <T keyName="document_ai_translate_button" />
              </Button>
            )}
            <DocumentExportMenu
              projectId={project.id}
              document={document}
              variant="contained"
            />
          </Box>
        }
      />
      <StyledColumns>
        {translations?.length ? (
          <TranslationsList
            key="list"
            width={mainContentWidth - previewWidth}
          />
        ) : (
          <EmptyListMessage loading={isLoading}>
            <T keyName="translations_nothing_found" />
          </EmptyListMessage>
        )}
        {Boolean(sidePanelWidth) && (
          <FloatingToolsPanel width={sidePanelWidth} />
        )}
        {previewOpen && (
          <DocumentPreview
            projectId={project.id}
            documentId={document.id}
            width={previewWidth}
            wide={previewWide}
            onToggleWide={() => setPreviewWide((w) => !w)}
            onClose={() => setPreviewOpen(false)}
          />
        )}
      </StyledColumns>
      <TranslationsToolbar />
      {aiTranslateOpen && (
        <DocumentAiTranslateDialog
          projectId={project.id}
          documentId={document.id}
          keyIds={selection.length ? selection : undefined}
          onClose={() => setAiTranslateOpen(false)}
          onFinished={() => {
            selectionClear();
            refetchTranslations();
          }}
        />
      )}
    </BaseProjectView>
  );
};

export const DocumentView = () => {
  const project = useProject();
  const match = useRouteMatch();
  const documentId = Number(match.params[PARAMS.DOCUMENT_ID]);
  const qaChecksEnabled = useQaChecksEnabled();
  const aiReviewFeatureEnabled = useAiReviewFeatureEnabled();

  const documentLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/documents/{documentId}',
    method: 'get',
    path: { projectId: project.id, documentId },
  });

  if (!documentLoadable.data) {
    return (
      <BaseProjectView windowTitle="" loading={documentLoadable.isLoading}>
        {null}
      </BaseProjectView>
    );
  }

  return (
    <TranslationsContextProvider
      projectId={project.id}
      baseLang={project.baseLanguage?.tag}
      updateLocalStorageLanguages
      aiPlayground={false}
      qaChecksEnabled={qaChecksEnabled}
      aiReviewFeatureEnabled={aiReviewFeatureEnabled}
      documentId={documentId}
    >
      <HideObserver />
      <HeaderNsContext>
        <DocumentContent document={documentLoadable.data} />
      </HeaderNsContext>
    </TranslationsContextProvider>
  );
};
