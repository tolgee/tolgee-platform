import React, { useState } from 'react';
import {
  Box,
  Dialog,
  DialogContent,
  DialogTitle,
  Switch,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { components } from 'tg.service/apiSchema.generated';
import { DialogCancelSaveActions } from 'tg.component/common/dialog/DialogCancelSaveActions';

type AssignmentModel =
  components['schemas']['ProjectTranslationMemoryAssignmentModel'];

type Props = {
  open: boolean;
  onClose: () => void;
  onFinished: () => void;
  projectId: number;
  assignment: AssignmentModel;
};

export const ProjectTmAssignmentDialog: React.VFC<Props> = ({
  open,
  onClose,
  onFinished,
  projectId,
  assignment,
}) => {
  const { t } = useTranslate();
  const [readAccess, setReadAccess] = useState(assignment.readAccess);
  const [writeAccess, setWriteAccess] = useState(assignment.writeAccess);

  const updateMutation = useApiMutation({
    url: '/v2/projects/{projectId}/translation-memories/{translationMemoryId}',
    method: 'put',
    invalidatePrefix: '/v2/projects/{projectId}/translation-memories',
  });

  const handleSave = () => {
    updateMutation.mutate(
      {
        path: {
          projectId,
          translationMemoryId: assignment.translationMemoryId,
        },
        content: {
          'application/json': {
            readAccess,
            writeAccess,
            priority: assignment.priority,
          },
        },
      },
      { onSuccess: onFinished }
    );
  };

  return (
    <Dialog open={open} onClose={onClose} maxWidth="xs" fullWidth>
      <DialogTitle>
        <T keyName="translation_memory_settings_title" />
      </DialogTitle>
      <DialogContent>
        <Box display="flex" alignItems="center" justifyContent="space-between">
          <Typography variant="body2">
            {t('project_tm_assignment_read')}
          </Typography>
          <Switch checked={readAccess} onChange={(_, v) => setReadAccess(v)} />
        </Box>
        <Typography variant="caption" color="text.secondary" mb={2}>
          <T keyName="project_tm_assignment_read_hint" />
        </Typography>

        <Box
          display="flex"
          alignItems="center"
          justifyContent="space-between"
          mt={2}
        >
          <Typography variant="body2">
            {t('project_tm_assignment_write')}
          </Typography>
          <Switch
            checked={writeAccess}
            onChange={(_, v) => setWriteAccess(v)}
          />
        </Box>
        <Typography variant="caption" color="text.secondary">
          <T keyName="project_tm_assignment_write_hint" />
        </Typography>
      </DialogContent>
      <DialogCancelSaveActions
        onCancel={onClose}
        onSave={handleSave}
        saving={updateMutation.isLoading}
      />
    </Dialog>
  );
};
