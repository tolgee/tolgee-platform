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
  paused: [PauseCircle, 'text.secondary'],
  'changed-in-git': [PauseCircle, 'text.secondary'],
  approved: [CheckVerified01, 'success.main'],
  closed: [SlashCircle01, 'text.secondary'],
  'waiting-pull-request': [GitPullRequest, 'info.main'],
  waiting: [Clock, 'text.secondary'],
  'pull-request': [GitPullRequest, 'info.main'],
  'up-to-date': [CheckCircle, 'success.main'],
};

export const GitBranchStatus = ({
  status,
  repository,
  changes,
  checking,
}: {
  status: StatusKind;
  repository: string;
  changes: number;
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
          <T
            keyName="git_status_checking_repository"
            defaultValue="Checking repository"
          />
        ) : (
          <T
            keyName="git_status_checking_pull_request"
            defaultValue="Checking {provider, select, GITLAB {MR} other {PR}} status"
            params={{ provider }}
          />
        )}
      </StyledStatus>
    );
  }

  return (
    <StyledStatus
      sx={{ color: isFailing ? 'error.main' : undefined }}
      data-cy="git-branch-status"
      data-cy-status={status}
      data-cy-changes={changes}
    >
      <Box display="flex" color={color}>
        <Icon width={18} height={18} />
      </Box>
      {status === 'approved' && changes === 0 && (
        <T
          keyName="git_status_pull_request_approved"
          defaultValue="{provider, select, GITLAB {MR} other {PR}} approved"
          params={{ provider }}
        />
      )}
      {status === 'approved' && changes > 0 && (
        <T
          keyName="git_status_pull_request_approved_changes"
          defaultValue="{provider, select, GITLAB {MR} other {PR}} approved · {count, plural, one {# change} other {# changes}}"
          params={{ provider, count: changes }}
        />
      )}
      {isPaused && (
        <T keyName="git_status_paused" defaultValue="Updates paused" />
      )}
      {status === 'closed' && (
        <T
          keyName="git_status_pull_request_closed"
          defaultValue="{provider, select, GITLAB {MR} other {PR}} closed without merging"
          params={{ provider }}
        />
      )}
      {isFailing && (
        <T
          keyName="git_status_failing"
          defaultValue="Can't push to {repository}"
          params={{ repository }}
        />
      )}
      {hasPullRequest && changes === 0 && (
        <T
          keyName="git_status_pull_request_open"
          defaultValue="{provider, select, GITLAB {MR} other {PR}} open"
          params={{ provider }}
        />
      )}
      {hasPullRequest && changes > 0 && (
        <T
          keyName="git_status_pull_request_open_changes"
          defaultValue="{provider, select, GITLAB {MR} other {PR}} open · {count, plural, one {# change} other {# changes}}"
          params={{ provider, count: changes }}
        />
      )}
      {status === 'up-to-date' && (
        <T keyName="git_status_up_to_date" defaultValue="Up to date" />
      )}
      {status === 'waiting' && (
        <T
          keyName="git_status_changes_waiting"
          defaultValue="Changes waiting"
        />
      )}
      {status === 'never' && (
        <T
          keyName="git_status_not_pushed"
          defaultValue="Waiting for the first push."
        />
      )}
    </StyledStatus>
  );
};
