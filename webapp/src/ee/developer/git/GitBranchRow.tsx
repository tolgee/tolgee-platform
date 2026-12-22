import { useState } from 'react';
import { Box, Button, styled } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import LoadingButton from 'tg.component/common/form/LoadingButton';
import { PullRequestTextLink } from 'tg.component/PullRequestTextLink';
import { confirmation } from 'tg.hooks/confirmation';
import { useProject } from 'tg.hooks/useProject';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { GitBranchArrow } from 'tg.ee.module/developer/git/GitBranchArrow';
import { GitBranchChip } from 'tg.ee.module/developer/git/GitBranchChip';
import { GitBranchMenu } from 'tg.ee.module/developer/git/GitBranchMenu';
import { GitBranchNote } from 'tg.ee.module/developer/git/GitBranchNote';
import {
  isOpenState,
  PushConfirmation,
  statusOf,
  StatusKind,
  wasHeld,
} from 'tg.ee.module/developer/git/gitBranchState';
import { GitBranchStatus } from 'tg.ee.module/developer/git/GitBranchStatus';
import {
  GitProviderType,
  useGitErrorTranslation,
  useGoToGitHub,
} from 'tg.ee.module/developer/git/gitConnect';
import { GitLabTokenDialog } from 'tg.ee.module/developer/git/GitLabTokenDialog';
import { GitPreviewDialog } from 'tg.ee.module/developer/git/GitPreviewDialog';
import { GitPushResult } from 'tg.ee.module/developer/git/GitPushResult';
import { GitTolgeeBranchChip } from 'tg.ee.module/developer/git/GitTolgeeBranchChip';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];
type BranchModel = components['schemas']['GitBranchMappingModel'];

const LIST_URL = '/v2/projects/{projectId}/git-repositories';

const StyledRow = styled('div')`
  grid-column: 1 / -1;
  display: grid;
  grid-template-columns: subgrid;
  align-items: center;
  padding: ${({ theme }) => theme.spacing(1.25, 2)};
  border-top: 1px solid ${({ theme }) => theme.palette.divider};
`;

type Props = {
  connection: ConnectionModel;
  branch: BranchModel;
  canPush: boolean;
  canManage: boolean;
  checking: boolean;
  onRefresh: () => void;
  /** Shown before the Git branch when the project uses branching. */
  tolgeeBranch: string | undefined;
  /** The row of another Tolgee branch than the default one can be configured and disconnected. */
  withMenu: boolean;
};

export const GitBranchRow = ({
  connection,
  branch,
  canPush,
  canManage,
  checking,
  onRefresh,
  tolgeeBranch,
  withMenu,
}: Props) => {
  const project = useProject();
  const { satisfiesPermission } = useProjectPermissions();
  const canPreview = canPush && satisfiesPermission('translations.view');
  const messaging = useMessage();
  const { t } = useTranslate();
  const translateGitError = useGitErrorTranslation();
  const gitHub = useGoToGitHub();
  const status = statusOf(branch);
  const [previewOpen, setPreviewOpen] = useState(false);
  const isHeld =
    status === 'approved' || status === 'paused' || status === 'changed-in-git';
  const needsRebuild =
    branch.mergeBlocker === 'BEHIND' ||
    branch.mergeBlocker === 'CONFLICT' ||
    branch.mergeBlocker === 'OTHER_CHANGES';
  const hasNothingToPush =
    status === 'up-to-date' ||
    (status === 'pull-request' && !needsRebuild) ||
    (status === 'approved' && !branch.hasPendingChanges && !needsRebuild);
  const showPush = !hasNothingToPush;
  const showPreview =
    status === 'changed-in-git' ||
    !(
      status === 'up-to-date' ||
      status === 'pull-request' ||
      (isHeld && !branch.hasPendingChanges)
    );
  const provider = connection.provider;
  const [changeTokenOpen, setChangeTokenOpen] = useState(false);
  const pushLabel = pushLabelOf(status, branch, provider, t);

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
            messaging.error(translateGitError(result.lastError));
            return;
          }
          if (wasHeld(result, confirmed)) return;
          messaging.success(
            <GitPushResult before={branch} after={result} provider={provider} />
          );
        },
      }
    );
  }

  function handlePush() {
    const held = heldPushOf(status, branch, provider, pushLabel);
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
      <Box
        minWidth={0}
        display="grid"
        gridTemplateColumns="minmax(0, 1fr)"
        gap={0.5}
      >
        <Box display="flex" alignItems="center" gap={1.5} flexWrap="wrap">
          {tolgeeBranch && (
            <>
              <GitTolgeeBranchChip name={tolgeeBranch} />
              <GitBranchArrow />
            </>
          )}
          <GitBranchChip name={branch.gitBranch} />
          <GitBranchStatus
            status={status}
            changes={branch.pullRequestChanges}
            pushesByItself={Boolean(branch.nextPushAt)}
            checking={checking}
          />
        </Box>
        <GitBranchNote status={status} branch={branch} />
      </Box>
      <Box display="flex" alignItems="center" gap={2} justifySelf="end">
        {status === 'failing-access' && canManage && connection.accessToken && (
          <Button
            size="small"
            color="primary"
            onClick={() => setChangeTokenOpen(true)}
            data-cy="git-change-token-button"
          >
            {t('git_change_token_button')}
          </Button>
        )}
        {changeTokenOpen && (
          <GitLabTokenDialog
            changedTokenId={connection.accessToken?.id}
            onClose={() => setChangeTokenOpen(false)}
            onDone={() => setChangeTokenOpen(false)}
          />
        )}
        {status === 'failing-access' &&
          canManage &&
          !connection.accessToken && (
            <LoadingButton
              size="small"
              color="primary"
              onClick={gitHub.reconnect}
              loading={gitHub.isLoading}
              data-cy="git-reconnect-button"
            >
              {t('git_reconnect_button')}
            </LoadingButton>
          )}
        {showPreview && (
          <Button
            size="small"
            onClick={() => setPreviewOpen(true)}
            disabled={!canPreview}
            data-cy="git-preview-button"
          >
            {t('git_preview_button')}
          </Button>
        )}
        {status === 'up-to-date' && (
          <Button
            size="small"
            color="inherit"
            onClick={onRefresh}
            disabled={!canPush || checking}
            data-cy="git-refresh-button"
          >
            {t('git_refresh_button')}
          </Button>
        )}
        {showPush && (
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
        )}
      </Box>
      {withMenu && branch.tolgeeBranchId && (
        <GitBranchMenu connection={connection} branch={branch} />
      )}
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

function heldPushOf(
  status: StatusKind,
  branch: BranchModel,
  provider: GitProviderType,
  pushLabel: string
) {
  const params = {
    provider,
    number: String(branch.pullRequestNumber),
    link: <PullRequestTextLink href={branch.pullRequestUrl} />,
  };
  const updatesApproved = (
    <T keyName="git_update_approved_dialog_message" params={params} />
  );
  if (status === 'approved') {
    return {
      confirmed: 'APPROVED' as const,
      title: (
        <T keyName="git_update_approved_dialog_title" params={{ provider }} />
      ),
      message: updatesApproved,
    };
  }
  const replacesCommits = (
    <T keyName="git_resume_updates_dialog_message" params={params} />
  );
  if (status === 'paused') {
    return {
      confirmed: 'REPLACE_COMMITS' as const,
      title: <T keyName="git_resume_updates_dialog_title" />,
      message: replacesCommits,
    };
  }
  if (status === 'changed-in-git') {
    const state = branch.pullRequestState;
    return {
      confirmed: 'REPLACE_COMMITS' as const,
      title: <T keyName="git_resume_updates_dialog_title" />,
      message: (
        <Box display="grid" gap={1}>
          <div>
            <T keyName="git_resume_git_edits_dialog_message" />
          </div>
          {isOpenState(state) && <div>{replacesCommits}</div>}
          {state === 'APPROVED' && <div>{updatesApproved}</div>}
        </Box>
      ),
    };
  }
  if (branch.mergeBlocker === 'OTHER_CHANGES') {
    return {
      confirmed: 'REPLACE_COMMITS' as const,
      title: pushLabel,
      message: replacesCommits,
    };
  }
  return undefined;
}

function pushLabelOf(
  status: StatusKind,
  branch: BranchModel,
  provider: GitProviderType,
  t: ReturnType<typeof useTranslate>['t']
) {
  if (status === 'paused' || status === 'changed-in-git') {
    return t('git_resume_updates_button');
  }
  if (isOpenState(branch.pullRequestState)) {
    return t('git_update_pull_request_button', {
      provider,
    });
  }
  return t('git_push_button');
}
