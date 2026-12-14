import { Link, styled } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { LinkExternal01 } from '@untitled-ui/icons-react';

import { useTimeDistance } from 'tg.hooks/useTimeDistance';
import { components } from 'tg.service/apiSchema.generated';
import { useErrorTranslation } from 'tg.translationTools/useErrorTranslation';

import {
  isOpenState,
  StatusKind,
} from 'tg.ee.module/developer/git/gitBranchState';
import { MONOSPACE } from 'tg.ee.module/developer/git/GitFileDiff';
import {
  pullRequestReference,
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

const StyledDot = styled('span')`
  margin: ${({ theme }) => theme.spacing(0, 0.75)};
`;

const StyledAutoMerge = styled('span')`
  &[data-cy-blocker='CHECKS_FAILED'] {
    color: ${({ theme }) => theme.palette.warning.main};
  }
`;

/** What an auto-merge pull request waits for, or why it was not merged at the last look. */
const AutoMergeNote = ({
  branch,
  separated = true,
}: {
  branch: BranchModel;
  /** A text stands before the note in the same line. */
  separated?: boolean;
}) => {
  const provider = useGitProvider();
  const { t } = useTranslate();
  const texts: Record<NonNullable<BranchModel['mergeBlocker']>, string> = {
    CHECKS_RUNNING: t(
      'git_auto_merge_waiting',
      'merges by itself when checks pass'
    ),
    CHECKS_FAILED: t(
      'git_auto_merge_checks_failed',
      'checks failed, not merged'
    ),
    NEEDS_APPROVAL: t('git_auto_merge_needs_approval', 'waits for an approval'),
    CONFLICT: t(
      'git_auto_merge_conflict',
      'not merged: conflict with {branch}',
      { branch: branch.gitBranch }
    ),
    BEHIND: t('git_auto_merge_behind', 'not merged: behind {branch}', {
      branch: branch.gitBranch,
    }),
    OTHER_CHANGES: t(
      'git_auto_merge_other_changes',
      'not merged: the branch holds other changes'
    ),
    OTHER: t(
      'git_auto_merge_blocked',
      'not merged: blocked on {provider, select, GITLAB {GitLab} other {GitHub}}',
      { provider }
    ),
  };
  if (branch.pushMethod !== 'PULL_REQUEST_AUTO_MERGE') return null;
  return (
    <>
      {separated && <StyledDot aria-hidden>·</StyledDot>}
      <StyledAutoMerge
        data-cy="git-auto-merge-note"
        data-cy-blocker={branch.mergeBlocker ?? 'CHECKS_RUNNING'}
      >
        {texts[branch.mergeBlocker ?? 'CHECKS_RUNNING']}
      </StyledAutoMerge>
    </>
  );
};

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

type BranchNoteProps = {
  status: StatusKind;
  branch: BranchModel;
};

export const GitBranchNote = ({ status, branch }: BranchNoteProps) => {
  const timeDistance = useTimeDistance();
  const { t } = useTranslate();
  const translateError = useErrorTranslation();
  const provider = useGitProvider();
  // A push that is due but not finished yet would read as "1 minute ago".
  const nextPush =
    branch.nextPushAt &&
    (branch.nextPushAt > Date.now()
      ? timeDistance(branch.nextPushAt)
      : t('time_difference_right_now', 'now'));

  /** GitLab is reached with an access token, so two failures read differently there. */
  function causeOf(error: string) {
    if (provider !== 'GITLAB') return translateError(error);
    if (error === 'git_provider_access_lost') {
      return t('git_access_token_stopped', 'The access token stopped working');
    }
    if (error === 'git_branch_protected') {
      return t(
        'git_branch_protected_gitlab',
        'The branch is protected. Allow the access token to push to it, or switch the branch to a merge request'
      );
    }
    return translateError(error);
  }

  if (status === 'failing' || status === 'failing-access') {
    const cause = causeOf(branch.lastError!);
    return (
      <>
        <StyledNote>
          {nextPush
            ? t('git_status_failing_retrying', '{cause}. Retrying {time}.', {
                cause,
                time: nextPush,
              })
            : cause}
        </StyledNote>
        {status === 'failing' && branch.lastErrorDetail && (
          <StyledNote>{branch.lastErrorDetail}</StyledNote>
        )}
      </>
    );
  }

  if (status === 'waiting-pull-request') {
    return (
      <StyledNote>
        <PullRequestLink branch={branch} />
        {nextPush ? (
          <T
            keyName="git_status_updates_at"
            defaultValue="updates {time}"
            params={{ time: nextPush }}
          />
        ) : (
          <T
            keyName="git_status_changes_waiting_note"
            defaultValue="changes waiting"
          />
        )}
        <AutoMergeNote branch={branch} />
      </StyledNote>
    );
  }

  const waitsToPush = status === 'waiting' || status === 'never';
  if (waitsToPush && nextPush && branch.pushMethod === 'COMMIT') {
    return (
      <StyledNote>
        <T
          keyName="git_status_commits_at"
          defaultValue="Pushes to {branch} {time}."
          params={{ branch: branch.gitBranch, time: nextPush }}
        />
      </StyledNote>
    );
  }

  const isAutoMerge = branch.pushMethod === 'PULL_REQUEST_AUTO_MERGE';
  if (status === 'never' && branch.nextPushAt && isAutoMerge) {
    return (
      <StyledNote>
        <T
          keyName="git_status_auto_merge_first_push_soon"
          defaultValue="Auto-merge {provider, select, GITLAB {MR} other {PR}} opens within a minute."
          params={{ provider }}
        />
      </StyledNote>
    );
  }

  if (status === 'never' && branch.nextPushAt) {
    return (
      <StyledNote>
        <T
          keyName="git_status_first_push_soon"
          defaultValue="{provider, select, GITLAB {MR} other {PR}} opens within a minute."
          params={{ provider }}
        />
      </StyledNote>
    );
  }

  if (status === 'waiting' && nextPush && isAutoMerge) {
    return (
      <StyledNote>
        <T
          keyName="git_status_auto_merge_opens_at"
          defaultValue="Auto-merge {provider, select, GITLAB {MR} other {PR}} opens {time}."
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
          defaultValue="{provider, select, GITLAB {MR} other {PR}} opens {time}."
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
          defaultValue="updated {time}"
          params={{ time: timeDistance(branch.lastPushedAt!) }}
        />
        <AutoMergeNote branch={branch} />
      </StyledNote>
    );
  }

  if (status === 'approved') {
    return (
      <StyledNote>
        <PullRequestLink branch={branch} />
        {branch.hasPendingChanges && (
          <T
            keyName="git_status_changes_waiting_note"
            defaultValue="changes waiting"
          />
        )}
        <AutoMergeNote branch={branch} separated={branch.hasPendingChanges} />
      </StyledNote>
    );
  }

  if (status === 'paused') {
    return (
      <StyledNote>
        <PullRequestLink branch={branch} />
        <T
          keyName="git_status_paused_note"
          defaultValue="Someone committed to this {provider, select, GITLAB {MR} other {PR}}."
          params={{ provider }}
        />
      </StyledNote>
    );
  }

  if (status === 'changed-in-git') {
    return (
      <StyledNote>
        {isOpenState(branch.pullRequestState) && (
          <PullRequestLink branch={branch} />
        )}
        <T
          keyName="git_status_changed_in_git_note"
          defaultValue="Someone changed the translation files in Git."
        />
      </StyledNote>
    );
  }

  if (status === 'closed') {
    return (
      <StyledNote>
        <PullRequestLink branch={branch} />
        <T
          keyName="git_status_closed_note"
          defaultValue="Reopens on new changes."
        />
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
          defaultValue="merged {time}"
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
          defaultValue="pushed {time}"
          params={{ time: timeDistance(branch.lastPushedAt!) }}
        />
      </StyledNote>
    );
  }

  return null;
};
