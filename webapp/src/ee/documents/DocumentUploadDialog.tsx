import { useState } from 'react';
import {
  Accordion,
  AccordionDetails,
  AccordionSummary,
  Alert,
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  LinearProgress,
  Typography,
} from '@mui/material';
import { T } from '@tolgee/react';
import { ChevronDown, File02, File06 } from '@untitled-ui/icons-react';
import { useQueryClient } from 'react-query';

import {
  invalidateUrlPrefix,
  useApiMutation,
} from 'tg.service/http/useQueryApi';
import { useProjectLanguages } from 'tg.hooks/useProjectLanguages';
import { useProjectActions } from 'tg.hooks/ProjectContext';
import { SingleFileDropzone } from 'tg.component/common/SingleFileDropzone';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { FilesType } from 'tg.fixtures/FileUploadFixtures';
import { TranslatedError } from 'tg.translationTools/TranslatedError';
import { ApiError } from 'tg.service/http/ApiError';
import { messageService } from 'tg.service/MessageService';
import { components } from 'tg.service/apiSchema.generated';
import { BatchOperationDialog } from 'tg.views/projects/translations/BatchOperations/OperationsSummary/BatchOperationDialog';
import { BatchJobModel } from 'tg.views/projects/translations/BatchOperations/types';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import {
  AutoTranslateValue,
  DocumentAutoTranslateFields,
} from 'tg.ee.module/documents/DocumentAutoTranslateFields';
import { useDocumentSettings } from 'tg.ee.module/documents/useDocumentSettings';

type DocumentModel = components['schemas']['DocumentModel'];
type SkippedReason = NonNullable<DocumentModel['autoTranslationSkippedReason']>;

const SkippedReasonMessage = ({ reason }: { reason: SkippedReason }) => {
  switch (reason) {
    case 'NO_LANGUAGES':
      return (
        <T keyName="document_upload_auto_translate_skipped_no_languages" />
      );
    case 'NO_PERMISSION':
      return (
        <T keyName="document_upload_auto_translate_skipped_no_permission" />
      );
    case 'NO_LLM_PROVIDER':
      return (
        <T keyName="document_upload_auto_translate_skipped_no_llm_provider" />
      );
  }
};

type Props = {
  projectId: number;
  onClose: () => void;
  onUploaded?: (document: DocumentModel) => void;
  /** Uploads the selected DOCX as a new version of this document. */
  replaceDocumentId?: number;
};

export const DocumentUploadDialog = ({
  projectId,
  onClose,
  onUploaded,
  replaceDocumentId,
}: Props) => {
  const [file, setFile] = useState<FilesType[number] | null>(null);
  const [job, setJob] = useState<BatchJobModel>();
  const [autoTranslateChange, setAutoTranslate] =
    useState<AutoTranslateValue>();
  const settings = useDocumentSettings(projectId);
  const { satisfiesPermission } = useProjectPermissions();
  const canAutoTranslate = satisfiesPermission('translations.batch-machine');
  const autoTranslate = canAutoTranslate
    ? autoTranslateChange ?? settings.value
    : undefined;
  const languages = useProjectLanguages();
  const { refetchBatchJobs } = useProjectActions();
  const queryClient = useQueryClient();

  const uploadMutation = useApiMutation({
    url: '/v2/projects/{projectId}/documents',
    method: 'post',
    invalidatePrefix: '/v2/projects/{projectId}/documents',
    fetchOptions: { disableErrorNotification: true },
  });

  const handleUpload = () => {
    if (!file) return;
    const autoTranslateEnabled = !!autoTranslate?.enabled;
    const autoTranslateTags = languages
      .filter((l) => autoTranslate?.languageIds.includes(l.id))
      .map((l) => l.tag);
    const autoTranslateQueryValue = () => {
      if (!canAutoTranslate) return false;
      // settings not loaded yet: the backend applies the project's settings
      if (!autoTranslate) return undefined;
      return autoTranslateEnabled && autoTranslateTags.length > 0;
    };
    uploadMutation.mutate(
      {
        path: { projectId },
        query: {
          documentId: replaceDocumentId,
          autoTranslate: autoTranslateQueryValue(),
          autoTranslateLanguageTags: autoTranslateEnabled
            ? autoTranslateTags
            : undefined,
        },
        content: { 'multipart/form-data': { file: file.file as any } },
      },
      {
        onSuccess(data) {
          messageService.success(<T keyName="document_upload_success" />);
          onUploaded?.(data);
          if (data.autoTranslationSkippedReason) {
            messageService.yell(
              <span data-cy="document-upload-auto-translate-skipped">
                <SkippedReasonMessage
                  reason={data.autoTranslationSkippedReason}
                />
              </span>,
              'warning'
            );
          }
          if (data.aiTranslationJob) {
            setJob(data.aiTranslationJob);
            refetchBatchJobs();
            return;
          }
          onClose();
        },
      }
    );
  };

  if (job) {
    return (
      <BatchOperationDialog
        operation={job}
        onClose={onClose}
        onFinished={() =>
          invalidateUrlPrefix(queryClient, [
            '/v2/projects/{projectId}/documents',
            '/v2/projects/{projectId}/translations',
          ])
        }
      />
    );
  }

  const errorCode = (uploadMutation.error as ApiError | null)?.code;
  const uploading = uploadMutation.isLoading;

  return (
    <Dialog
      open
      onClose={uploading ? undefined : onClose}
      maxWidth="sm"
      fullWidth
      data-cy="document-upload-dialog"
    >
      <DialogTitle>
        {replaceDocumentId ? (
          <T keyName="document_replace_title" />
        ) : (
          <T keyName="document_upload_title" />
        )}
      </DialogTitle>
      <DialogContent>
        <SingleFileDropzone
          file={file}
          onFileSelect={(f) => {
            uploadMutation.reset();
            setFile(f);
          }}
          acceptedFileTypes={
            replaceDocumentId
              ? [{ extension: '.docx', icon: File06 }]
              : [
                  { extension: '.docx', icon: File06 },
                  { extension: '.pdf', icon: File02 },
                ]
          }
          helperText={
            replaceDocumentId ? (
              <T keyName="document_replace_hint" />
            ) : (
              <T keyName="document_upload_hint" />
            )
          }
        />
        {autoTranslate && (
          <Accordion
            disableGutters
            elevation={0}
            sx={{ mt: 2, '&:before': { display: 'none' } }}
            data-cy="document-upload-auto-translate"
          >
            <AccordionSummary
              expandIcon={<ChevronDown />}
              sx={{ px: 0 }}
              data-cy="document-upload-auto-translate-summary"
            >
              <Typography variant="body2">
                <T
                  keyName="document_upload_auto_translate_summary"
                  params={{
                    count: autoTranslate.enabled
                      ? autoTranslate.languageIds.length
                      : 0,
                  }}
                />
              </Typography>
            </AccordionSummary>
            <AccordionDetails sx={{ px: 0 }}>
              <DocumentAutoTranslateFields
                value={autoTranslate}
                onChange={setAutoTranslate}
                disabled={uploading}
              />
            </AccordionDetails>
          </Accordion>
        )}
        {uploading && (
          <Box data-cy="document-upload-progress">
            <LinearProgress />
            <Typography variant="body2" color="text.secondary" mt={1}>
              <T keyName="document_upload_processing" />
            </Typography>
          </Box>
        )}
        {errorCode && (
          <Alert severity="error" data-cy="document-upload-error">
            <TranslatedError code={errorCode} />
          </Alert>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={uploading}>
          <T keyName="global_form_cancel" />
        </Button>
        <LoadingButton
          onClick={handleUpload}
          variant="contained"
          color="primary"
          disabled={!file}
          loading={uploading}
          data-cy="document-upload-submit"
        >
          <T keyName="document_upload_submit" />
        </LoadingButton>
      </DialogActions>
    </Dialog>
  );
};
