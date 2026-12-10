import { useState } from 'react';
import {
  Box,
  Button,
  IconButton,
  Menu,
  MenuItem,
  styled,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { DotsVertical, Plus } from '@untitled-ui/icons-react';

import { useIsBranchingEnabled } from 'tg.component/branching/useIsBranchingEnabled';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { PullRequestTextLink } from 'tg.component/PullRequestTextLink';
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
import { useBranchesService } from 'tg.views/projects/translations/context/services/useBranchesService';

import { GitBranchChip } from './GitBranchChip';
import { GitBranchDialog } from './GitBranchDialog';
import { useGoToGitHub } from './gitConnect';
import { GitProviderIcon } from './GitProviderIcon';
import { GitConnectDialog } from './GitConnectDialog';
import { useDisconnect, useDisconnectBranch } from './gitDisconnect';
import { findGitFormat } from './gitFormats';
import { GitPreviewDialog } from './GitPreviewDialog';
import { GitScheduleBadge } from './gitSchedule';
import { GitBranchArrow, GitTolgeeBranchChip } from './GitTolgeeBranch';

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

const StyledFooter = styled('div')`
  display: flex;
  padding: ${({ theme }) => theme.spacing(1, 0.75)};
  border-top: 1px solid ${({ theme }) => theme.palette.divider};
`;

const MENU_BUTTON_SIZE = 34;

type Props = {
  data: ConnectionModel;
  canPush: boolean;
  canManage: boolean;
  /** Without the feature a connection can only be disconnected. */
  canEdit: boolean;
  /** The provider is being asked about the open pull requests of this repository. */
  checking: boolean;
};

export const GitRepositoryCard = ({
  data,
  canPush,
  canManage,
  canEdit,
  checking,
}: Props) => {
  const format = findGitFormat(data.format, data.structureDelimiter);

  const [editOpen, setEditOpen] = useState(false);
  const [addBranchOpen, setAddBranchOpen] = useState(false);
  const disconnect = useDisconnect(data);
  const project = useProject();
  const branching = useIsBranchingEnabled();
  const tolgeeBranches = useBranchesService({ projectId: project.id });
  const connected = data.branches.map((b) => b.tolgeeBranchId);
  // Rows of other Tolgee branches stay when branching is switched off, and must still be removable.
  const hasBranchRows = data.branches.some((b) => b.tolgeeBranchId);
  const canManageBranches =
    canManage && canEdit && (branching || hasBranchRows);
  const canAddBranch =
    branching &&
    canManageBranches &&
    tolgeeBranches.branches.some(
      (b) => !b.isDefault && !connected.includes(b.id)
    );

  return (
    <StyledCard
      data-cy="git-repository-card"
      data-cy-name={data.repositoryFullName}
    >
      <StyledHeader>
        <GitProviderIcon provider={data.provider} width={20} height={20} />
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
        {canEdit && (
          <Button
            size="small"
            sx={{ minWidth: 0 }}
            onClick={() => setEditOpen(true)}
            data-cy="git-edit-button"
          >
            <T keyName="git_edit_button" defaultValue="Edit" />
          </Button>
        )}
        {canManage && !canEdit && (
          <Button
            size="small"
            onClick={disconnect}
            data-cy="git-disconnect-button"
          >
            <T keyName="git_disconnect_button" defaultValue="Disconnect" />
          </Button>
        )}
      </StyledHeader>
      {editOpen && (
        <GitConnectDialog
          connection={data}
          onClose={() => setEditOpen(false)}
        />
      )}
      {data.branches.map((branch) => (
        <BranchRow
          key={branch.id}
          connection={data}
          branch={branch}
          canPush={canPush}
          canManage={canManage}
          checking={checking && isOpenState(branch.pullRequestState)}
          tolgeeBranch={
            branch.tolgeeBranchName ??
            (branching ? tolgeeBranches.default?.name : undefined)
          }
          withMenu={canManageBranches}
        />
      ))}
      {canAddBranch && (
        <StyledFooter>
          <Button
            size="small"
            color="inherit"
            onClick={() => setAddBranchOpen(true)}
            startIcon={<Plus width={16} height={16} />}
            data-cy="git-add-branch-button"
          >
            <T keyName="git_branch_add_button" defaultValue="Add branch" />
          </Button>
        </StyledFooter>
      )}
      {addBranchOpen && (
        <GitBranchDialog
          connection={data}
          onClose={() => setAddBranchOpen(false)}
        />
      )}
    </StyledCard>
  );
};

type BranchRowProps = {
  connection: ConnectionModel;
  branch: BranchModel;
  canPush: boolean;
  canManage: boolean;
  checking: boolean;
  /** Shown before the Git branch when the project uses branching. */
  tolgeeBranch: string | undefined;
  /** The rows of a repository keep a place for the menu, so their buttons line up. */
  withMenu: boolean;
};

const BranchRow = ({
  connection,
  branch,
  canPush,
  canManage,
  checking,
  tolgeeBranch,
  withMenu,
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
          {tolgeeBranch && (
            <>
              <GitTolgeeBranchChip name={tolgeeBranch} />
              <GitBranchArrow />
            </>
          )}
          <GitBranchChip name={branch.gitBranch} />
          <GitBranchStatus
            status={status}
            repository={connection.repositoryFullName}
            changes={branch.pullRequestChanges}
            checking={checking}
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
      {withMenu && (
        <Box width={MENU_BUTTON_SIZE} flexShrink={0}>
          {branch.tolgeeBranchId && (
            <BranchMenu connection={connection} branch={branch} />
          )}
        </Box>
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

type BranchMenuProps = {
  connection: ConnectionModel;
  branch: BranchModel;
};

const BranchMenu = ({ connection, branch }: BranchMenuProps) => {
  const { t } = useTranslate();
  const [anchor, setAnchor] = useState<HTMLElement | null>(null);
  const [configureOpen, setConfigureOpen] = useState(false);
  const disconnect = useDisconnectBranch(connection, branch);

  return (
    <>
      <IconButton
        size="small"
        sx={{ width: MENU_BUTTON_SIZE, height: MENU_BUTTON_SIZE }}
        onClick={(e) => setAnchor(e.currentTarget)}
        aria-label={t('git_branch_menu_label', 'More actions')}
        data-cy="git-branch-menu-button"
      >
        <DotsVertical width={20} height={20} />
      </IconButton>
      <Menu
        anchorEl={anchor}
        open={Boolean(anchor)}
        onClose={() => setAnchor(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
        transformOrigin={{ vertical: 'top', horizontal: 'right' }}
      >
        <MenuItem
          onClick={() => {
            setAnchor(null);
            setConfigureOpen(true);
          }}
          data-cy="git-branch-menu-configure"
        >
          {t('git_branch_menu_configure', 'Configure')}
        </MenuItem>
        <MenuItem
          onClick={() => {
            setAnchor(null);
            disconnect();
          }}
          sx={{ color: 'error.main' }}
          data-cy="git-branch-menu-disconnect"
        >
          {t('git_disconnect_button', 'Disconnect')}
        </MenuItem>
      </Menu>
      {configureOpen && (
        <GitBranchDialog
          connection={connection}
          branch={branch}
          onClose={() => setConfigureOpen(false)}
        />
      )}
    </>
  );
};

function heldPushOf(status: StatusKind, branch: BranchModel) {
  const params = {
    number: String(branch.pullRequestNumber),
    link: <PullRequestTextLink href={branch.pullRequestUrl} />,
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
          defaultValue="PR <link>#{number}</link> is approved. Updating it may dismiss the approval and runs CI again."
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
          defaultValue="Commits that other people added to PR <link>#{number}</link> will be replaced."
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
