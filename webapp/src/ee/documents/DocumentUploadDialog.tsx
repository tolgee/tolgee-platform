import { useState } from 'react';
import {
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
import { File02, File06 } from '@untitled-ui/icons-react';

import { useApiMutation } from 'tg.service/http/useQueryApi';
import { SingleFileDropzone } from 'tg.component/common/SingleFileDropzone';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { FilesType } from 'tg.fixtures/FileUploadFixtures';
import { TranslatedError } from 'tg.translationTools/TranslatedError';
import { ApiError } from 'tg.service/http/ApiError';
import { messageService } from 'tg.service/MessageService';
import { components } from 'tg.service/apiSchema.generated';

type DocumentModel = components['schemas']['DocumentModel'];

type Props = {
  projectId: number;
  onClose: () => void;
  onUploaded?: (document: DocumentModel) => void;
  /** Uploads the selected DOCX as a new version of the document with this name. */
  replaceName?: string;
};

export const DocumentUploadDialog = ({
  projectId,
  onClose,
  onUploaded,
  replaceName,
}: Props) => {
  const [file, setFile] = useState<FilesType[number] | null>(null);

  const uploadMutation = useApiMutation({
    url: '/v2/projects/{projectId}/documents',
    method: 'post',
    invalidatePrefix: '/v2/projects/{projectId}/documents',
    fetchOptions: { disableErrorNotification: true },
  });

  const handleUpload = () => {
    if (!file) return;
    const content = replaceName
      ? new File([file.file], replaceName, { type: file.file.type })
      : file.file;
    uploadMutation.mutate(
      {
        path: { projectId },
        content: { 'multipart/form-data': { file: content as any } },
      },
      {
        onSuccess(data) {
          messageService.success(<T keyName="document_upload_success" />);
          onUploaded?.(data);
          onClose();
        },
      }
    );
  };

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
        {replaceName ? (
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
            replaceName
              ? [{ extension: '.docx', icon: File06 }]
              : [
                  { extension: '.docx', icon: File06 },
                  { extension: '.pdf', icon: File02 },
                ]
          }
          helperText={
            replaceName ? (
              <T keyName="document_replace_hint" />
            ) : (
              <T keyName="document_upload_hint" />
            )
          }
        />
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
