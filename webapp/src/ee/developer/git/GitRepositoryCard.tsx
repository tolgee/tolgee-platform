import { useState } from 'react';
import { Box, Button, styled, Typography } from '@mui/material';
import { T } from '@tolgee/react';
import { Plus } from '@untitled-ui/icons-react';

import { useIsBranchingEnabled } from 'tg.component/branching/useIsBranchingEnabled';
import { useProject } from 'tg.hooks/useProject';
import { GitBranchDialog } from 'tg.ee.module/developer/git/GitBranchDialog';
import { GitBranchRow } from 'tg.ee.module/developer/git/GitBranchRow';
import { isChecked } from 'tg.ee.module/developer/git/gitBranchState';
import { GitProviderContext } from 'tg.ee.module/developer/git/gitConnect';
import { GitConnectDialog } from 'tg.ee.module/developer/git/GitConnectDialog';
import { useDisconnect } from 'tg.ee.module/developer/git/gitDisconnect';
import { findGitFormat } from 'tg.ee.module/developer/git/gitFormats';
import { GitProviderIcon } from 'tg.ee.module/developer/git/GitProviderIcon';
import { GitScheduleBadge } from 'tg.ee.module/developer/git/GitScheduleBadge';
import { components } from 'tg.service/apiSchema.generated';
import { useBranchesService } from 'tg.views/projects/translations/context/services/useBranchesService';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];

const StyledCard = styled('div')`
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto auto;
  column-gap: ${({ theme }) => theme.spacing(2)};
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  border: 1px solid ${({ theme }) => theme.palette.divider};
  background: ${({ theme }) => theme.palette.background.paper};
`;

const StyledHeader = styled('div')`
  grid-column: 1 / -1;
  display: grid;
  grid-template-columns: subgrid;
  align-items: center;
  padding: ${({ theme }) => theme.spacing(1, 2)};
  min-height: 46px;
`;

const StyledFooter = styled('div')`
  grid-column: 1 / -1;
  display: flex;
  padding: ${({ theme }) => theme.spacing(1, 0.75)};
  border-top: 1px solid ${({ theme }) => theme.palette.divider};
`;

type Props = {
  data: ConnectionModel;
  canPush: boolean;
  canManage: boolean;
  /** Without the feature a connection can only be disconnected. */
  canEdit: boolean;
  /** The provider is being asked about the branches of the project. */
  checking: boolean;
  onRefresh: () => void;
};

export const GitRepositoryCard = ({
  data,
  canPush,
  canManage,
  canEdit,
  checking,
  onRefresh,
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
    <GitProviderContext.Provider value={data.provider}>
      <StyledCard
        sx={{
          gridTemplateColumns: canManage ? undefined : 'minmax(0, 1fr) auto',
        }}
        data-cy="git-repository-card"
        data-cy-name={data.repositoryFullName}
      >
        <StyledHeader>
          <Box display="flex" alignItems="center" gap={2} minWidth={0}>
            <GitProviderIcon provider={data.provider} width={20} height={20} />
            <Typography fontWeight={700} noWrap>
              {data.repositoryFullName}
            </Typography>
            <GitScheduleBadge schedule={data.pushSchedule} />
          </Box>
          <Typography
            variant="body2"
            color="text.secondary"
            noWrap
            justifySelf="end"
            pr={1.25}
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
              <T keyName="git_edit_button" />
            </Button>
          )}
          {canManage && !canEdit && (
            <Button
              size="small"
              onClick={disconnect}
              data-cy="git-disconnect-button"
            >
              <T keyName="git_disconnect_button" />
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
          <GitBranchRow
            key={branch.id}
            connection={data}
            branch={branch}
            canPush={canPush}
            canManage={canManage}
            checking={checking && isChecked(branch)}
            onRefresh={onRefresh}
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
              <T keyName="git_branch_add_button" />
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
    </GitProviderContext.Provider>
  );
};
