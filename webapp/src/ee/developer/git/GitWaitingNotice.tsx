import { Alert, Button } from '@mui/material';
import { T } from '@tolgee/react';

import { useGoToGitHub } from 'tg.ee.module/developer/git/gitConnect';

/**
 * A member asked an owner on GitHub to approve the app. Checking again is a trip to GitHub: the
 * person's token is not kept, so the list cannot be read again without it.
 */
export const GitWaitingNotice = () => {
  const gitHub = useGoToGitHub();
  return (
    <Alert
      severity="info"
      role="status"
      data-cy="git-connect-waiting"
      sx={{ '& .MuiAlert-action': { alignItems: 'center', paddingTop: 0 } }}
      action={
        <Button
          color="inherit"
          size="small"
          onClick={gitHub.signIn}
          disabled={gitHub.isLoading}
          sx={{ whiteSpace: 'nowrap' }}
          data-cy="git-connect-waiting-check"
        >
          <T
            keyName="git_connect_waiting_check_again"
            defaultValue="Check again"
          />
        </Button>
      }
    >
      <T
        keyName="git_connect_waiting_for_owner"
        defaultValue="Some repositories are not listed until an owner on GitHub approves the app."
      />
    </Alert>
  );
};
