import { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Checkbox,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  Radio,
  RadioGroup,
  Typography,
} from '@mui/material';
import { T } from '@tolgee/react';

import { useApiMutation } from 'tg.service/http/useQueryApi';
import { useProjectLanguages } from 'tg.hooks/useProjectLanguages';
import { useProjectActions } from 'tg.hooks/ProjectContext';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { TranslatedError } from 'tg.translationTools/TranslatedError';
import { ApiError } from 'tg.service/http/ApiError';
import { BatchOperationDialog } from 'tg.views/projects/translations/BatchOperations/OperationsSummary/BatchOperationDialog';
import { BatchJobModel } from 'tg.views/projects/translations/BatchOperations/types';

type Props = {
  projectId: number;
  documentId: number;
  keyIds?: number[];
  onClose: () => void;
  onFinished?: () => void;
};

export const DocumentAiTranslateDialog = ({
  projectId,
  documentId,
  keyIds,
  onClose,
  onFinished,
}: Props) => {
  const languages = useProjectLanguages().filter((l) => !l.base);
  const [selected, setSelected] = useState(languages.map((l) => l.tag));
  const [overwrite, setOverwrite] = useState(false);
  const [job, setJob] = useState<BatchJobModel>();
  const { refetchBatchJobs } = useProjectActions();

  const startMutation = useApiMutation({
    url: '/v2/projects/{projectId}/documents/{documentId}/ai-translate',
    method: 'post',
    fetchOptions: { disableErrorNotification: true },
  });

  const handleStart = () =>
    startMutation.mutate(
      {
        path: { projectId, documentId },
        content: {
          'application/json': {
            languageTags: selected,
            overwriteExisting: overwrite,
            keyIds,
          },
        },
      },
      {
        onSuccess(data) {
          setJob(data);
          refetchBatchJobs();
        },
      }
    );

  if (job) {
    return (
      <BatchOperationDialog
        operation={job}
        onClose={onClose}
        onFinished={() => onFinished?.()}
      />
    );
  }

  const toggle = (tag: string) =>
    setSelected((tags) =>
      tags.includes(tag) ? tags.filter((t) => t !== tag) : [...tags, tag]
    );

  const errorCode = (startMutation.error as ApiError | null)?.code;

  return (
    <Dialog
      open
      onClose={onClose}
      maxWidth="xs"
      fullWidth
      data-cy="document-ai-translate-dialog"
    >
      <DialogTitle>
        <T keyName="document_ai_translate_title" />
      </DialogTitle>
      <DialogContent>
        <Typography variant="body2" color="text.secondary" mb={2}>
          <T keyName="document_ai_translate_description" />
        </Typography>
        {keyIds && (
          <Alert severity="info" sx={{ mb: 2 }}>
            <T
              keyName="document_ai_translate_selected"
              params={{ count: keyIds.length }}
            />
          </Alert>
        )}
        <Typography variant="subtitle2">
          <T keyName="document_ai_translate_languages" />
        </Typography>
        <Box display="grid" mb={2}>
          {languages.map((language) => (
            <FormControlLabel
              key={language.tag}
              control={
                <Checkbox
                  checked={selected.includes(language.tag)}
                  onChange={() => toggle(language.tag)}
                  data-cy="document-ai-translate-language"
                  data-cy-language={language.tag}
                />
              }
              label={language.name}
            />
          ))}
        </Box>
        <RadioGroup
          value={overwrite ? 'overwrite' : 'empty'}
          onChange={(e) => setOverwrite(e.target.value === 'overwrite')}
        >
          <FormControlLabel
            value="empty"
            control={<Radio data-cy="document-ai-translate-only-empty" />}
            label={<T keyName="document_ai_translate_only_empty" />}
          />
          <FormControlLabel
            value="overwrite"
            control={<Radio data-cy="document-ai-translate-overwrite" />}
            label={<T keyName="document_ai_translate_overwrite" />}
          />
        </RadioGroup>
        {errorCode && (
          <Alert severity="error" sx={{ mt: 1 }}>
            <TranslatedError code={errorCode} />
          </Alert>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>
          <T keyName="global_form_cancel" />
        </Button>
        <LoadingButton
          variant="contained"
          color="primary"
          disabled={!selected.length}
          loading={startMutation.isLoading}
          onClick={handleStart}
          data-cy="document-ai-translate-submit"
        >
          <T keyName="document_ai_translate_submit" />
        </LoadingButton>
      </DialogActions>
    </Dialog>
  );
};
