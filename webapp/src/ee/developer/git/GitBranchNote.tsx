import { Link, styled } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { LinkExternal01 } from '@untitled-ui/icons-react';

import { useTimeDistance } from 'tg.hooks/useTimeDistance';
import { components } from 'tg.service/apiSchema.generated';

import {
  isOpenState,
  StatusKind,
} from 'tg.ee.module/developer/git/gitBranchState';
import { GitAutoMergeNote } from 'tg.ee.module/developer/git/GitAutoMergeNote';
import { MONOSPACE } from 'tg.constants/monospace';
import {
  pullRequestReference,
  useGitErrorTranslation,
  useGitProvider,
} from 'tg.ee.module/developer/git/gitConnect';

type BranchModel = components['schemas']['GitBranchMappingModel'];

const StyledNote = styled('div')`
  ${({ theme }) => theme.typography.body2};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

const StyledPullRequestLink = styled(Link)`
  display: inline-flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.5)};
  margin-right: ${({ theme }) => theme.spacing(0.75)};
  color: ${({ theme }) => theme.palette.text.primary};
`;

const PullRequestLink = ({ branch }: { branch: BranchModel }) => {
  const provider = useGitProvider();
  return (
    <StyledPullRequestLink
      href={branch.pullRequestUrl}
      target="_blank"
      rel="noopener noreferrer"
      underline="always"
      data-cy="git-pull-request-link"
      data-cy-number={branch.pullRequestNumber}
    >
      {pullRequestReference(provider, branch.pullRequestNumber)}
      <LinkExternal01 width={13} height={13} />
    </StyledPullRequestLink>
  );
};

/** The row shows its branch already, and a provider's own text may end with a full stop of its own. */
function detailOf(branch: BranchModel) {
  const detail = branch.lastErrorDetail?.replace(/\.$/, '');
  if (!detail || detail === branch.gitBranch) return undefined;
  return detail;
}

type BranchNoteProps = {
  status: StatusKind;
  branch: BranchModel;
};

export const GitBranchNote = ({ status, branch }: BranchNoteProps) => {
  const timeDistance = useTimeDistance();
  const { t } = useTranslate();
  const causeOf = useGitErrorTranslation();
  const provider = useGitProvider();
  // A push that is due but not finished yet would read as "1 minute ago".
  const nextPush =
    branch.nextPushAt &&
    (branch.nextPushAt > Date.now()
      ? timeDistance(branch.nextPushAt)
      : t('time_difference_right_now'));

  if (status === 'failing' || status === 'failing-access') {
    const reason = causeOf(branch.lastError!);
    const detail = status === 'failing' ? detailOf(branch) : undefined;
    const cause = detail
      ? t('git_status_failing_cause_detail', { cause: reason, detail })
      : reason;
    return (
      <StyledNote>
        {nextPush
          ? t('git_status_failing_retrying', {
              cause,
              time: nextPush,
            })
          : t('git_status_failing_reason', { cause })}
      </StyledNote>
    );
  }

  if (status === 'waiting-pull-request') {
    return (
      <StyledNote>
        <PullRequestLink branch={branch} />
        {nextPush ? (
          <T keyName="git_status_updates_at" params={{ time: nextPush }} />
        ) : (
          <T keyName="git_status_new_changes_ready" />
        )}
        <GitAutoMergeNote branch={branch} />
      </StyledNote>
    );
  }

  const waitsToPush = status === 'waiting' || status === 'never';
  if (waitsToPush && nextPush && branch.pushMethod === 'COMMIT') {
    return (
      <StyledNote>
        <T keyName="git_status_commits_at" params={{ time: nextPush }} />
      </StyledNote>
    );
  }

  const isAutoMerge = branch.pushMethod === 'PULL_REQUEST_AUTO_MERGE';
  if (status === 'never' && branch.nextPushAt && isAutoMerge) {
    return (
      <StyledNote>
        <T
          keyName="git_status_auto_merge_first_push_soon"
          params={{ provider }}
        />
      </StyledNote>
    );
  }

  if (status === 'never' && branch.nextPushAt) {
    return (
      <StyledNote>
        <T keyName="git_status_first_push_soon" params={{ provider }} />
      </StyledNote>
    );
  }

  if (status === 'waiting' && nextPush && isAutoMerge) {
    return (
      <StyledNote>
        <T
          keyName="git_status_auto_merge_opens_at"
          params={{ provider, time: nextPush }}
        />
      </StyledNote>
    );
  }

  if (status === 'waiting' && nextPush) {
    return (
      <StyledNote>
        <T
          keyName="git_status_opens_at"
          params={{ provider, time: nextPush }}
        />
      </StyledNote>
    );
  }

  if (status === 'pull-request') {
    return (
      <StyledNote>
        <PullRequestLink branch={branch} />
        <T
          keyName="git_status_updated_at"
          params={{ time: timeDistance(branch.lastPushedAt!) }}
        />
        <GitAutoMergeNote branch={branch} />
      </StyledNote>
    );
  }

  if (status === 'approved') {
    return (
      <StyledNote>
        <PullRequestLink branch={branch} />
        {branch.hasPendingChanges && (
          <T keyName="git_status_new_changes_ready" />
        )}
        {!branch.hasPendingChanges &&
          branch.pushMethod !== 'PULL_REQUEST_AUTO_MERGE' && (
            <T keyName="git_status_ready_to_merge" />
          )}
        <GitAutoMergeNote
          branch={branch}
          separated={branch.hasPendingChanges}
        />
      </StyledNote>
    );
  }

  if (status === 'paused') {
    return (
      <StyledNote>
        <PullRequestLink branch={branch} />
        <T keyName="git_status_paused_note" params={{ provider }} />
      </StyledNote>
    );
  }

  if (status === 'changed-in-git') {
    return (
      <StyledNote>
        {isOpenState(branch.pullRequestState) ? (
          <>
            <PullRequestLink branch={branch} />
            <T keyName="git_status_changed_in_git_pr_note" />
          </>
        ) : (
          <T keyName="git_status_changed_in_git_note" />
        )}
      </StyledNote>
    );
  }

  if (status === 'closed') {
    return (
      <StyledNote>
        <PullRequestLink branch={branch} />
        <T keyName="git_status_closed_note" params={{ provider }} />
      </StyledNote>
    );
  }

  if (
    status === 'up-to-date' &&
    branch.pullRequestState === 'MERGED' &&
    branch.pullRequestMergedAt
  ) {
    return (
      <StyledNote>
        <PullRequestLink branch={branch} />
        <T
          keyName="git_status_merged_at"
          params={{ time: timeDistance(branch.pullRequestMergedAt) }}
        />
      </StyledNote>
    );
  }

  if (status === 'up-to-date') {
    return (
      <StyledNote>
        {branch.commitUrl && branch.commitSha && (
          <StyledPullRequestLink
            href={branch.commitUrl}
            target="_blank"
            rel="noopener noreferrer"
            underline="always"
            sx={{ fontFamily: MONOSPACE }}
            data-cy="git-commit-link"
          >
            {branch.commitSha.slice(0, 7)}
            <LinkExternal01 width={13} height={13} />
          </StyledPullRequestLink>
        )}
        <T
          keyName="git_status_pushed_at"
          params={{ time: timeDistance(branch.lastPushedAt!) }}
        />
      </StyledNote>
    );
  }

  return null;
};
