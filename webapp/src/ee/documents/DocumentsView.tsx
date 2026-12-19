import { useState } from 'react';
import {
  Box,
  Chip,
  IconButton,
  styled,
  Tooltip,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Trash01 } from '@untitled-ui/icons-react';
import { Link } from 'react-router-dom';

import { BaseProjectView } from 'tg.views/projects/BaseProjectView';
import { LINKS, PARAMS } from 'tg.constants/links';
import { useProject } from 'tg.hooks/useProject';
import { useProjectLanguages } from 'tg.hooks/useProjectLanguages';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import {
  invalidateUrlPrefix,
  useApiMutation,
  useApiQuery,
} from 'tg.service/http/useQueryApi';
import { useQueryClient } from 'react-query';
import { PaginatedHateoasList } from 'tg.component/common/list/PaginatedHateoasList';
import { EmptyListMessage } from 'tg.component/common/EmptyListMessage';
import { TranslationStatesBar } from 'tg.views/projects/TranslationStatesBar';
import { confirmation } from 'tg.hooks/confirmation';
import { useDateFormatter } from 'tg.hooks/useLocale';
import { useEnabledFeatures } from 'tg.globalContext/helpers';
import { DisabledFeatureBanner } from 'tg.component/common/DisabledFeatureBanner';
import { components } from 'tg.service/apiSchema.generated';
import { useConfig } from 'tg.globalContext/helpers';
import { Stars } from 'tg.component/CustomIcons';

import { DocumentUploadDialog } from './DocumentUploadDialog';
import { DocumentExportMenu } from './DocumentExportMenu';
import { DocumentAiTranslateDialog } from './DocumentAiTranslateDialog';

type DocumentModel = components['schemas']['DocumentModel'];
type LanguageModel = components['schemas']['LanguageModel'];

const StyledRow = styled('div')`
  display: grid;
  grid-template-columns: minmax(200px, 2fr) 120px minmax(200px, 3fr) 110px auto;
  gap: ${({ theme }) => theme.spacing(2)};
  align-items: center;
  padding: ${({ theme }) => theme.spacing(1.5, 2)};
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};
`;

const StyledName = styled(Link)`
  display: flex;
  align-items: center;
  gap: 8px;
  overflow: hidden;
  color: ${({ theme }) => theme.palette.text.primary};
  font-weight: 500;
  text-decoration: none;
  word-break: break-word;
  &:hover {
    text-decoration: underline;
  }
`;

const StyledLanguage = styled('div')`
  display: grid;
  grid-template-columns: 50px 1fr;
  gap: 8px;
  align-items: center;
  font-size: 13px;
`;

export const getStatesBarStats = (
  document: DocumentModel,
  languageTag: string
) => {
  const counts = document.stateCounts[languageTag] ?? {};
  const total = document.segmentCount || 1;
  const percent = (state: string) => ((counts[state] ?? 0) / total) * 100;
  return {
    keyCount: document.segmentCount,
    languageCount: 1,
    translationStatePercentages: {
      REVIEWED: percent('REVIEWED'),
      TRANSLATED: percent('TRANSLATED'),
      UNTRANSLATED: 100 - percent('REVIEWED') - percent('TRANSLATED'),
    },
  };
};

const DocumentRow = ({
  document,
  projectId,
  languages,
}: {
  document: DocumentModel;
  projectId: number;
  languages: LanguageModel[];
}) => {
  const { satisfiesPermission } = useProjectPermissions();
  const { t } = useTranslate();
  const formatDate = useDateFormatter();
  const config = useConfig();
  const [aiTranslateOpen, setAiTranslateOpen] = useState(false);
  const queryClient = useQueryClient();
  const deleteMutation = useApiMutation({
    url: '/v2/projects/{projectId}/documents/{documentId}',
    method: 'delete',
    invalidatePrefix: '/v2/projects/{projectId}/documents',
  });

  const handleDelete = () =>
    confirmation({
      title: <T keyName="document_delete_title" />,
      message: (
        <T
          keyName="document_delete_message"
          params={{ name: document.name, b: <b /> }}
        />
      ),
      onConfirm: () =>
        deleteMutation.mutate({
          path: { projectId, documentId: document.id },
        }),
    });

  return (
    <StyledRow data-cy="document-row">
      <StyledName
        to={LINKS.PROJECT_DOCUMENT.build({
          [PARAMS.PROJECT_ID]: projectId,
          [PARAMS.DOCUMENT_ID]: document.id,
        })}
        data-cy="document-row-name"
      >
        {document.name}
        <Chip size="small" label={document.format} />
      </StyledName>
      <Box>
        <Typography variant="body2">
          <T
            keyName="document_segment_count"
            params={{ count: document.segmentCount }}
          />
        </Typography>
        <Typography variant="body2" color="text.secondary">
          <T
            keyName="document_word_count"
            params={{ count: document.wordCount }}
          />
        </Typography>
      </Box>
      <Box display="grid" gap={0.5}>
        {languages.map((language) => (
          <StyledLanguage key={language.tag}>
            <Tooltip title={language.name}>
              <span>{language.tag}</span>
            </Tooltip>
            <TranslationStatesBar
              labels={false}
              stats={getStatesBarStats(document, language.tag)}
            />
          </StyledLanguage>
        ))}
      </Box>
      <Typography variant="body2" color="text.secondary">
        {document.updatedAt ? formatDate(new Date(document.updatedAt)) : null}
      </Typography>
      <Box display="flex" alignItems="center">
        {config.llm.enabled &&
          satisfiesPermission('translations.batch-machine') && (
            <Tooltip title={t('document_ai_translate_button')}>
              <IconButton
                size="small"
                onClick={() => setAiTranslateOpen(true)}
                aria-label={t('document_ai_translate_button')}
                data-cy="document-row-ai-translate"
              >
                <Stars width={18} height={18} />
              </IconButton>
            </Tooltip>
          )}
        <DocumentExportMenu projectId={projectId} document={document} />
        {satisfiesPermission('keys.delete') && (
          <Tooltip title={t('document_delete_tooltip')}>
            <IconButton
              size="small"
              onClick={handleDelete}
              aria-label={t('document_delete_tooltip')}
              data-cy="document-delete-button"
            >
              <Trash01 width={18} height={18} />
            </IconButton>
          </Tooltip>
        )}
      </Box>
      {aiTranslateOpen && (
        <DocumentAiTranslateDialog
          projectId={projectId}
          documentId={document.id}
          onClose={() => setAiTranslateOpen(false)}
          onFinished={() =>
            invalidateUrlPrefix(
              queryClient,
              '/v2/projects/{projectId}/documents'
            )
          }
        />
      )}
    </StyledRow>
  );
};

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
