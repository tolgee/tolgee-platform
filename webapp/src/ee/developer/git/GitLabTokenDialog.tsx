import { Dialog, DialogTitle } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import {
  GitLabTokenStep,
  GitLabTokenStepProps,
} from 'tg.ee.module/developer/git/GitLabTokenStep';

/**
 * The token step over what it was opened from: to add a token for a repository no kept one
 * reaches, or to replace a kept one. Cancel closes only this dialog.
 */
export const GitLabTokenDialog = (props: GitLabTokenStepProps) => {
  const { t } = useTranslate();
  return (
    <Dialog
      open
      onClose={props.onClose}
      maxWidth="md"
      data-cy="git-gitlab-token-dialog"
    >
      <DialogTitle>
        {props.changedTokenId !== undefined
          ? t('git_gitlab_change_token_title')
          : t('git_gitlab_add_token_title')}
      </DialogTitle>
      <GitLabTokenStep {...props} />
    </Dialog>
  );
};
