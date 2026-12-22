import { useEffect, useState } from 'react';
import { Box, Button, Chip, styled, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Eye } from '@untitled-ui/icons-react';
import { LINKS, PARAMS } from 'tg.constants/links';
import { useProject } from 'tg.hooks/useProject';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { EmptyListMessage } from 'tg.component/common/EmptyListMessage';
import { BaseProjectView } from 'tg.views/projects/BaseProjectView';
import {
  useTranslationsActions,
  useTranslationsSelector,
} from 'tg.views/projects/translations/context/TranslationsContext';
import { TranslationsHeader } from 'tg.views/projects/translations/TranslationHeader/TranslationsHeader';
import { TranslationsList } from 'tg.views/projects/translations/TranslationsList/TranslationsList';
import { FloatingToolsPanel } from 'tg.views/projects/translations/ToolsPanel/FloatingToolsPanel';
import { TranslationsToolbar } from 'tg.views/projects/translations/TranslationsToolbar';
import { BatchOperationsChangeIndicator } from 'tg.views/projects/translations/BatchOperations/BatchOperationsChangeIndicator';
import { useTranslationsShortcuts } from 'tg.views/projects/translations/context/shortcuts/useTranslationsShortcuts';
import { components } from 'tg.service/apiSchema.generated';
import { useConfig } from 'tg.globalContext/helpers';
import { Stars } from 'tg.component/CustomIcons';
import { DocumentExportMenu } from 'tg.ee.module/documents/DocumentExportMenu';
import { DocumentPreview } from 'tg.ee.module/documents/DocumentPreview';
import { DocumentAiTranslateDialog } from 'tg.ee.module/documents/DocumentAiTranslateDialog';
import { PdfBanner } from 'tg.ee.module/documents/PdfBanner';

type DocumentModel = components['schemas']['DocumentModel'];

const StyledColumns = styled('div')`
  display: grid;
  grid-template-columns: 1fr auto auto;
  align-items: start;
`;

export const DocumentContent = ({ document }: { document: DocumentModel }) => {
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
  const selectedLanguages = useTranslationsSelector((c) => c.selectedLanguages);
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
        countLabel={(count) => (
          <T keyName="document_segment_count" params={{ count }} />
        )}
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
              selectedLanguages={selectedLanguages}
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
