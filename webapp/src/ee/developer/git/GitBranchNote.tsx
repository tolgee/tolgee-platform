import { Link, styled } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { LinkExternal01 } from '@untitled-ui/icons-react';

import { useTimeDistance } from 'tg.hooks/useTimeDistance';
import { components } from 'tg.service/apiSchema.generated';
import { useErrorTranslation } from 'tg.translationTools/useErrorTranslation';

import { StatusKind } from 'tg.ee.module/developer/git/gitBranchState';
import { MONOSPACE } from 'tg.ee.module/developer/git/GitFileDiff';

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

const PullRequestLink = ({ branch }: { branch: BranchModel }) => (
  <StyledPullRequestLink
    href={branch.pullRequestUrl}
    target="_blank"
    rel="noopener noreferrer"
    underline="always"
    data-cy="git-pull-request-link"
    data-cy-number={branch.pullRequestNumber}
  >
    #{branch.pullRequestNumber}
    <LinkExternal01 width={13} height={13} />
  </StyledPullRequestLink>
);

type BranchNoteProps = {
  status: StatusKind;
  branch: BranchModel;
};

export const GitBranchNote = ({ status, branch }: BranchNoteProps) => {
  const timeDistance = useTimeDistance();
  const { t } = useTranslate();
  const translateError = useErrorTranslation();
  // A push that is due but not finished yet would read as "1 minute ago".
  const nextPush =
    branch.nextPushAt &&
    (branch.nextPushAt > Date.now()
      ? timeDistance(branch.nextPushAt)
      : t('time_difference_right_now', 'now'));

  if (status === 'failing' || status === 'failing-access') {
    const cause = translateError(branch.lastError!);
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
      </StyledNote>
    );
  }

  if (status === 'never' && branch.nextPushAt) {
    return (
      <StyledNote>
        <T
          keyName="git_status_first_push_soon"
          defaultValue="PR opens within a minute."
        />
      </StyledNote>
    );
  }

  if (status === 'waiting' && nextPush && branch.pushMethod === 'COMMIT') {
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
  if (status === 'waiting' && nextPush) {
    return (
      <StyledNote>
        <T
          keyName="git_status_opens_at"
          defaultValue="PR opens {time}."
          params={{ time: nextPush }}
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
      </StyledNote>
    );
  }

  if (status === 'paused') {
    return (
      <StyledNote>
        <PullRequestLink branch={branch} />
        <T keyName="git_status_paused_note" defaultValue="Someone committed." />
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
