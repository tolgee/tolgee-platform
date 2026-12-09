import { useState } from 'react';
import { Box, Button, Link, styled, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { GitHub } from 'tg.component/CustomIcons';
import { confirmation } from 'tg.hooks/confirmation';
import { useProject } from 'tg.hooks/useProject';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { GitBranchNote } from 'tg.ee.module/developer/git/GitBranchNote';
import { GitBranchStatus } from 'tg.ee.module/developer/git/GitBranchStatus';
import {
  isOpenState,
  PushConfirmation,
  statusOf,
  StatusKind,
  wasHeld,
} from 'tg.ee.module/developer/git/gitBranchState';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { TranslatedError } from 'tg.translationTools/TranslatedError';

import { GitBranchChip } from './GitBranchChip';
import { useGoToGitHub } from './gitConnect';
import { findGitFormat } from './gitFormats';
import { GitPreviewDialog } from './GitPreviewDialog';
import { GitScheduleBadge } from './gitSchedule';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];
type BranchModel = components['schemas']['GitBranchMappingModel'];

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
  const showPreview = !(
    status === 'up-to-date' ||
    status === 'pull-request' ||
    (isHeld && !branch.hasPendingChanges)
  );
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
          if (wasHeld(result, confirmed)) return;
          messaging.success(<PushResult before={branch} after={result} />);
        },
      }
    );
  }

  function handlePush() {
    const held = heldPushOf(status, branch);
    if (!held) {
      push();
      return;
    }
    confirmation({
      title: held.title,
      message: held.message,
      onConfirm: () => push(held.confirmed),
    });
  }

  return (
    <StyledRow data-cy="git-branch-row" data-cy-branch={branch.gitBranch}>
      <Box flexGrow={1} minWidth={0} display="grid" gap={0.5}>
        <Box display="flex" alignItems="center" gap={1.5} flexWrap="wrap">
          <GitBranchChip name={branch.gitBranch} />
          <GitBranchStatus
            status={status}
            repository={connection.repositoryFullName}
            changes={branch.pullRequestChanges}
          />
        </Box>
        <GitBranchNote status={status} branch={branch} />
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
      {showPreview && (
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
          withPushButton={!isHeld}
          onPush={handlePush}
          onClose={() => setPreviewOpen(false)}
        />
      )}
    </StyledRow>
  );
};

function heldPushOf(status: StatusKind, branch: BranchModel) {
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
    return {
      confirmed: 'APPROVED' as const,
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
    };
  }
  if (status === 'paused') {
    return {
      confirmed: 'REPLACE_COMMITS' as const,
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
    };
  }
  return undefined;
}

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
