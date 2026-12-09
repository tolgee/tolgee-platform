import { styled } from '@mui/material';
import { T } from '@tolgee/react';
import { Clock } from '@untitled-ui/icons-react';

import { useGoToGitHub } from 'tg.ee.module/developer/git/gitConnect';
import {
  GitHubLink,
  StyledHelp,
} from 'tg.ee.module/developer/git/GitConnectHelp';

const StyledNotice = styled(StyledHelp)`
  display: flex;
  align-items: flex-start;
  gap: ${({ theme }) => theme.spacing(0.75)};
`;

/** A member asked an owner on GitHub to approve the app. Refreshing is the only way to learn more. */
export const GitWaitingNotice = () => {
  const gitHub = useGoToGitHub();
  return (
    <StyledNotice role="status" data-cy="git-connect-waiting">
      <Clock width={16} height={16} style={{ flex: 'none', marginTop: 1 }} />
      <span>
        <T
          keyName="git_connect_waiting_for_owner"
          defaultValue="Waiting for an owner on GitHub to approve the app. Its repositories show up here once it is approved. <refresh>Refresh</refresh>"
          params={{ refresh: <GitHubLink onClick={gitHub.signIn} /> }}
        />
      </span>
    </StyledNotice>
  );
};
