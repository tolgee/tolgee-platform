import {
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
  Typography,
} from '@mui/material';
import { XClose } from '@untitled-ui/icons-react';
import { useTranslate } from '@tolgee/react';

import { CommunityShareContent } from 'tg.views/projects/project/components/CommunityShareContent';
import { useCommunitySetupTexts } from 'tg.views/projects/project/components/useCommunitySetupTexts';

type Props = {
  projectId: number;
  shared: boolean;
  saving: boolean;
  onDone: () => void;
  onClose: () => void;
};

export const CommunityShareDialog = ({
  projectId,
  shared,
  saving,
  onDone,
  onClose,
}: Props) => {
  const { t } = useTranslate();
  const stepTexts = useCommunitySetupTexts();

  return (
    <Dialog
      open
      onClose={onClose}
      fullWidth
      maxWidth="sm"
      data-cy="community-share-dialog"
    >
      <DialogTitle sx={{ pb: 1 }}>
        <Box display="flex" alignItems="center" justifyContent="space-between">
          {t('community_settings_share', 'Share it')}
          <IconButton
            size="small"
            onClick={onClose}
            aria-label={t('global_close_button', 'Close')}
            data-cy="community-share-dialog-close"
          >
            <XClose />
          </IconButton>
        </Box>
      </DialogTitle>
      <DialogContent>
        <Typography variant="body2" color="text.secondary" mb={2}>
          {stepTexts.share.hint}
        </Typography>
        <CommunityShareContent projectId={projectId} />
      </DialogContent>
      <DialogActions>
        {shared ? (
          <Button onClick={onClose} data-cy="community-share-close">
            {t('global_close_button', 'Close')}
          </Button>
        ) : (
          <Button
            color="primary"
            variant="contained"
            onClick={onDone}
            disabled={saving}
            data-cy="community-share-done"
          >
            {t('community_share_i_did_it', 'I did it')}
          </Button>
        )}
      </DialogActions>
    </Dialog>
  );
};
