import { Box, CircularProgress, styled } from '@mui/material';
import { T } from '@tolgee/react';
import {
  AlertCircle,
  CheckCircle,
  CheckVerified01,
  Clock,
  GitPullRequest,
  PauseCircle,
  SlashCircle01,
} from '@untitled-ui/icons-react';

import { StatusKind } from 'tg.ee.module/developer/git/gitBranchState';
import { useGitProvider } from 'tg.ee.module/developer/git/gitConnect';

const StyledStatus = styled('span')`
  display: inline-flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.75)};
  font-weight: 500;
`;

const ICONS: Record<StatusKind, [typeof Clock, string | undefined]> = {
  'failing-access': [AlertCircle, undefined],
  failing: [AlertCircle, undefined],
  never: [Clock, 'text.secondary'],
  paused: [PauseCircle, undefined],
  'changed-in-git': [PauseCircle, undefined],
  approved: [CheckVerified01, 'success.main'],
  closed: [SlashCircle01, 'text.secondary'],
  'waiting-pull-request': [GitPullRequest, 'info.main'],
  waiting: [Clock, 'text.secondary'],
  'pull-request': [GitPullRequest, 'info.main'],
  'up-to-date': [CheckCircle, 'success.main'],
};

export const GitBranchStatus = ({
  status,
  changes,
  pushesByItself,
  checking,
}: {
  status: StatusKind;
  changes: number;
  pushesByItself: boolean;
  /** The provider is being asked about the branch, so the stored status may be out of date. */
  checking: boolean;
}) => {
  const provider = useGitProvider();
  const isFailing = status === 'failing' || status === 'failing-access';
  const hasPullRequest =
    status === 'pull-request' || status === 'waiting-pull-request';
  const isPaused = status === 'paused' || status === 'changed-in-git';
  const checksRepository = !(
    hasPullRequest ||
    status === 'approved' ||
    status === 'paused'
  );
  const [Icon, color] = ICONS[status];

  if (checking) {
    return (
      <StyledStatus data-cy="git-branch-status" data-cy-status="checking">
        <CircularProgress size={18} />
        {checksRepository ? (
          <T keyName="git_status_checking_repository" />
        ) : (
          <T keyName="git_status_checking_pull_request" params={{ provider }} />
        )}
      </StyledStatus>
    );
  }

  return (
    <StyledStatus
      sx={{
        color:
          (isFailing && 'error.main') ||
          (isPaused && 'warning.main') ||
          undefined,
      }}
      data-cy="git-branch-status"
      data-cy-status={status}
      data-cy-changes={changes}
    >
      <Box display="flex" color={color}>
        <Icon width={18} height={18} />
      </Box>
      {status === 'approved' && changes === 0 && (
        <T keyName="git_status_pull_request_approved" params={{ provider }} />
      )}
      {status === 'approved' && changes > 0 && (
        <T
          keyName="git_status_pull_request_approved_changes"
          params={{ provider, count: changes }}
        />
      )}
      {isPaused && <T keyName="git_status_paused" />}
      {status === 'closed' && (
        <T keyName="git_status_pull_request_closed" params={{ provider }} />
      )}
      {isFailing && <T keyName="git_status_failing" />}
      {hasPullRequest && changes === 0 && (
        <T keyName="git_status_pull_request_open" params={{ provider }} />
      )}
      {hasPullRequest && changes > 0 && (
        <T
          keyName="git_status_pull_request_open_changes"
          params={{ provider, count: changes }}
        />
      )}
      {status === 'up-to-date' && <T keyName="git_status_up_to_date" />}
      {status === 'waiting' && pushesByItself && (
        <T keyName="git_status_changes_waiting" />
      )}
      {status === 'waiting' && !pushesByItself && (
        <T keyName="git_status_ready_to_push" />
      )}
      {status === 'never' && pushesByItself && (
        <T keyName="git_status_not_pushed" />
      )}
      {status === 'never' && !pushesByItself && (
        <T keyName="git_status_ready_for_first_push" />
      )}
    </StyledStatus>
  );
};
