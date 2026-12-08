import { useState } from 'react';
import { Box, Button, Link, styled, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import {
  AlertCircle,
  CheckCircle,
  CheckVerified01,
  Clock,
  GitPullRequest,
  LinkExternal01,
  PauseCircle,
  SlashCircle01,
} from '@untitled-ui/icons-react';

import LoadingButton from 'tg.component/common/form/LoadingButton';
import { GitHub } from 'tg.component/CustomIcons';
import { confirmation } from 'tg.hooks/confirmation';
import { useProject } from 'tg.hooks/useProject';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { useTimeDistance } from 'tg.hooks/useTimeDistance';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { TranslatedError } from 'tg.translationTools/TranslatedError';
import { useErrorTranslation } from 'tg.translationTools/useErrorTranslation';

import { GitBranchChip } from './GitBranchChip';
import { useGoToGitHub } from './gitConnect';
import { findGitFormat } from './gitFormats';
import { GitPreviewDialog } from './GitPreviewDialog';
import { GitScheduleBadge } from './gitSchedule';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];
type BranchModel = components['schemas']['GitBranchMappingModel'];
type PushConfirmation = 'APPROVED' | 'REPLACE_COMMITS';

const LIST_URL = '/v2/projects/{projectId}/git-repositories';

const StyledCard = styled('div')`
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  border: 1px solid ${({ theme }) => theme.palette.divider};
  background: ${({ theme }) => theme.palette.background.paper};
`;

const StyledHeader = styled('div')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(2)};
  padding: ${({ theme }) => theme.spacing(1, 2)};
  min-height: 46px;
`;

const StyledRow = styled('div')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(2)};
  padding: ${({ theme }) => theme.spacing(1.25, 2)};
  border-top: 1px solid ${({ theme }) => theme.palette.divider};
`;

const StyledStatus = styled('span')`
  display: inline-flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.75)};
  font-weight: 500;
`;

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

type Props = {
  data: ConnectionModel;
  canPush: boolean;
  canManage: boolean;
};

export const GitRepositoryCard = ({ data, canPush, canManage }: Props) => {
  const project = useProject();
  const messaging = useMessage();
  const format = findGitFormat(data.format, data.structureDelimiter);

  const deleteMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}',
    method: 'delete',
    invalidatePrefix: LIST_URL,
  });

  function handleDisconnect() {
    confirmation({
      title: (
        <T
          keyName="git_disconnect_dialog_title"
          defaultValue="Disconnect repository"
        />
      ),
      message: (
        <T
          keyName="git_disconnect_dialog_message"
          defaultValue="No more pull requests will be opened in <b>{repository}</b>. Open pull requests stay as they are."
          params={{ repository: data.repositoryFullName, b: <b /> }}
        />
      ),
      onConfirm() {
        deleteMutation.mutate(
          { path: { projectId: project.id, connectionId: data.id } },
          {
            onSuccess() {
              messaging.success(
                <T
                  keyName="git_disconnect_success"
                  defaultValue="Repository disconnected"
                />
              );
            },
          }
        );
      },
    });
  }

  return (
    <StyledCard
      data-cy="git-repository-card"
      data-cy-name={data.repositoryFullName}
    >
      <StyledHeader>
        <GitHub width={20} height={20} />
        <Typography fontWeight={700} noWrap>
          {data.repositoryFullName}
        </Typography>
        <GitScheduleBadge schedule={data.pushSchedule} />
        <Typography
          variant="body2"
          color="text.secondary"
          noWrap
          flexGrow={1}
          textAlign="right"
        >
          {format?.name ?? data.format}
        </Typography>
        {canManage && (
          <Button
            size="small"
            onClick={handleDisconnect}
            data-cy="git-disconnect-button"
          >
            <T keyName="git_disconnect_button" defaultValue="Disconnect" />
          </Button>
        )}
      </StyledHeader>
      {data.branches.map((branch) => (
        <BranchRow
          key={branch.id}
          connection={data}
          branch={branch}
          canPush={canPush}
          canManage={canManage}
        />
      ))}
    </StyledCard>
  );
};

type BranchRowProps = {
  connection: ConnectionModel;
  branch: BranchModel;
  canPush: boolean;
  canManage: boolean;
};

const BranchRow = ({
  connection,
  branch,
  canPush,
  canManage,
}: BranchRowProps) => {
  const project = useProject();
  const messaging = useMessage();
  const { t } = useTranslate();
  const gitHub = useGoToGitHub();
  const status = statusOf(branch);
  const [previewOpen, setPreviewOpen] = useState(false);
  const isHeld = status === 'approved' || status === 'paused';
  const nothingWaits =
    status === 'up-to-date' ||
    status === 'pull-request' ||
    (isHeld && !branch.hasPendingChanges);
  const pushLabel = pushLabelOf(status, branch, t);

  const pushMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}/branches/{branchMappingId}/push',
    method: 'post',
    invalidatePrefix: LIST_URL,
  });

  function push(confirmed?: PushConfirmation) {
    pushMutation.mutate(
      {
        path: {
          projectId: project.id,
          connectionId: connection.id,
          branchMappingId: branch.id,
        },
        query: { confirmed },
      },
      {
        onSuccess(result) {
          setPreviewOpen(false);
          if (result.lastError) {
            messaging.error(<TranslatedError code={result.lastError} />);
            return;
          }
          // Nothing was pushed: the row shows why.
          const state = result.pullRequestState;
          if (state === 'PAUSED' || (state === 'APPROVED' && !confirmed)) {
            return;
          }
          messaging.success(<PushResult before={branch} after={result} />);
        },
      }
    );
  }

  function handlePush() {
    const params = {
      number: String(branch.pullRequestNumber),
      link: (
        <Link
          href={branch.pullRequestUrl}
          target="_blank"
          rel="noreferrer noopener"
        />
      ),
    };
    if (status === 'approved') {
      confirmation({
        title: (
          <T
            keyName="git_update_approved_dialog_title"
            defaultValue="Update approved pull request"
          />
        ),
        message: (
          <T
            keyName="git_update_approved_dialog_message"
            defaultValue="<link>PR #{number}</link> is approved. Updating it may dismiss the approval and runs CI again."
            params={params}
          />
        ),
        onConfirm: () => push('APPROVED'),
      });
      return;
    }
    if (status === 'paused') {
      confirmation({
        title: (
          <T
            keyName="git_resume_updates_dialog_title"
            defaultValue="Resume updates"
          />
        ),
        message: (
          <T
            keyName="git_resume_updates_dialog_message"
            defaultValue="Commits that other people added to <link>PR #{number}</link> will be replaced."
            params={params}
          />
        ),
        onConfirm: () => push('REPLACE_COMMITS'),
      });
      return;
    }
    push();
  }

  return (
    <StyledRow data-cy="git-branch-row" data-cy-branch={branch.gitBranch}>
      <Box flexGrow={1} minWidth={0} display="grid" gap={0.5}>
        <Box display="flex" alignItems="center" gap={1.5} flexWrap="wrap">
          <GitBranchChip name={branch.gitBranch} />
          <BranchStatus
            status={status}
            repository={connection.repositoryFullName}
            changes={branch.pullRequestChanges}
          />
        </Box>
        <BranchNote status={status} branch={branch} />
      </Box>
      {status === 'failing-access' && canManage && (
        <LoadingButton
          size="small"
          color="primary"
          onClick={gitHub.reconnect}
          loading={gitHub.isLoading}
          data-cy="git-reconnect-button"
        >
          {t('git_reconnect_button', 'Reconnect')}
        </LoadingButton>
      )}
      {!nothingWaits && (
        <Button
          size="small"
          onClick={() => setPreviewOpen(true)}
          disabled={!canPush}
          data-cy="git-preview-button"
        >
          {t('git_preview_button', 'Preview')}
        </Button>
      )}
      <LoadingButton
        size="small"
        color={status === 'approved' ? 'inherit' : 'primary'}
        onClick={handlePush}
        loading={pushMutation.isLoading}
        disabled={!canPush}
        data-cy="git-push-button"
      >
        {pushLabel}
      </LoadingButton>
      {previewOpen && (
        <GitPreviewDialog
          connection={connection}
          branch={branch}
          pushLabel={pushLabel}
          isPushing={pushMutation.isLoading}
          canPush={!isHeld}
          onPush={handlePush}
          onClose={() => setPreviewOpen(false)}
        />
      )}
    </StyledRow>
  );
};

const PushResult = ({
  before,
  after,
}: {
  before: BranchModel;
  after: BranchModel;
}) => {
  const number = after.pullRequestNumber;
  if (!number || !isOpenState(after.pullRequestState)) {
    return <T keyName="git_status_up_to_date" defaultValue="Up to date" />;
  }
  if (number !== before.pullRequestNumber) {
    return (
      <T
        keyName="git_push_pull_request_opened"
        defaultValue="Pull request #{number} opened"
        params={{ number: String(number) }}
      />
    );
  }
  if (after.lastPushedAt === before.lastPushedAt) {
    return (
      <T
        keyName="git_push_pull_request_up_to_date"
        defaultValue="Pull request #{number} is up to date"
        params={{ number: String(number) }}
      />
    );
  }
  return (
    <T
      keyName="git_push_pull_request_updated"
      defaultValue="Pull request #{number} updated"
      params={{ number: String(number) }}
    />
  );
};

type StatusKind =
  | 'failing-access'
  | 'failing'
  | 'never'
  | 'paused'
  | 'approved'
  | 'closed'
  | 'waiting-pull-request'
  | 'waiting'
  | 'pull-request'
  | 'up-to-date';

function isHeldState(state: BranchModel['pullRequestState']) {
  return state === 'APPROVED' || state === 'PAUSED';
}

function isOpenState(state: BranchModel['pullRequestState']) {
  return state === 'OPEN' || isHeldState(state);
}

function pushLabelOf(
  status: StatusKind,
  branch: BranchModel,
  t: ReturnType<typeof useTranslate>['t']
) {
  if (status === 'paused') {
    return t('git_resume_updates_button', 'Resume updates');
  }
  if (isOpenState(branch.pullRequestState)) {
    return t('git_update_pull_request_button', 'Update PR');
  }
  return t('git_push_button', 'Push now');
}

function statusOf(branch: BranchModel): StatusKind {
  const state = branch.pullRequestState;
  const hasPullRequest = state === 'OPEN';
  if (branch.lastError === 'git_provider_access_lost') return 'failing-access';
  if (branch.lastError) return 'failing';
  if (!branch.lastPushedAt) return 'never';
  if (state === 'PAUSED') return 'paused';
  if (state === 'APPROVED') return 'approved';
  if (state === 'CLOSED' && !branch.hasPendingChanges) return 'closed';
  if (branch.hasPendingChanges && hasPullRequest) return 'waiting-pull-request';
  if (branch.hasPendingChanges) return 'waiting';
  if (hasPullRequest) return 'pull-request';
  return 'up-to-date';
}

const BranchStatus = ({
  status,
  repository,
  changes,
}: {
  status: StatusKind;
  repository: string;
  changes: number;
}) => {
  const isFailing = status === 'failing' || status === 'failing-access';
  const hasPullRequest =
    status === 'pull-request' || status === 'waiting-pull-request';
  const isWaiting = status === 'waiting' || status === 'never';
  const isMuted = status === 'paused' || status === 'closed';

  return (
    <StyledStatus
      sx={{ color: isFailing ? 'error.main' : undefined }}
      data-cy="git-branch-status"
      data-cy-status={status}
      data-cy-changes={changes}
    >
      {isFailing && <AlertCircle width={18} height={18} />}
      {hasPullRequest && (
        <Box display="flex" color="info.main">
          <GitPullRequest width={18} height={18} />
        </Box>
      )}
      {status === 'up-to-date' && (
        <Box display="flex" color="success.main">
          <CheckCircle width={18} height={18} />
        </Box>
      )}
      {isWaiting && (
        <Box display="flex" color="text.secondary">
          <Clock width={18} height={18} />
        </Box>
      )}
      {status === 'approved' && (
        <Box display="flex" color="success.main">
          <CheckVerified01 width={18} height={18} />
        </Box>
      )}
      {isMuted && (
        <Box display="flex" color="text.secondary">
          {status === 'paused' ? (
            <PauseCircle width={18} height={18} />
          ) : (
            <SlashCircle01 width={18} height={18} />
          )}
        </Box>
      )}
      {status === 'approved' && changes === 0 && (
        <T
          keyName="git_status_pull_request_approved"
          defaultValue="PR approved"
        />
      )}
      {status === 'approved' && changes > 0 && (
        <T
          keyName="git_status_pull_request_approved_changes"
          defaultValue="PR approved · {count, plural, one {# change} other {# changes}}"
          params={{ count: changes }}
        />
      )}
      {status === 'paused' && (
        <T keyName="git_status_paused" defaultValue="Updates paused" />
      )}
      {status === 'closed' && (
        <T
          keyName="git_status_pull_request_closed"
          defaultValue="PR closed without merging"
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
        <T keyName="git_status_pull_request_open" defaultValue="PR open" />
      )}
      {hasPullRequest && changes > 0 && (
        <T
          keyName="git_status_pull_request_open_changes"
          defaultValue="PR open · {count, plural, one {# change} other {# changes}}"
          params={{ count: changes }}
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

const PullRequestLink = ({ branch }: { branch: BranchModel }) => (
  <StyledPullRequestLink
    href={branch.pullRequestUrl}
    target="_blank"
    rel="noopener noreferrer"
    underline="always"
    data-cy="git-pull-request-link"
  >
    #{branch.pullRequestNumber}
    <LinkExternal01 width={13} height={13} />
  </StyledPullRequestLink>
);

type BranchNoteProps = {
  status: StatusKind;
  branch: BranchModel;
};

const BranchNote = ({ status, branch }: BranchNoteProps) => {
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
