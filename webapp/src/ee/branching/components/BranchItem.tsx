import { components } from 'tg.service/apiSchema.generated';
import {
  Box,
  IconButton,
  Menu,
  MenuItem,
  styled,
  Tooltip,
  Typography,
} from '@mui/material';
import React, { useState } from 'react';
import {
  DotsVertical,
  GitMerge,
  RefreshCcw01,
  ShieldTick,
} from '@untitled-ui/icons-react';
import { DefaultBranchChip } from 'tg.component/branching/DefaultBranchChip';
import { BranchNameLink } from 'tg.ee.module/branching/components/BranchNameLink';
import { AvatarImg } from 'tg.component/common/avatar/AvatarImg';
import { useDateFormatter } from 'tg.hooks/useLocale';
import { useTimeDistance } from 'tg.hooks/useTimeDistance';
import { BranchAction } from 'tg.ee.module/branching/components/BranchAction';
import { BranchEventChip } from 'tg.ee.module/branching/components/BranchEventChip';
import { T } from '@tolgee/react';
import { LabelHint } from 'tg.component/common/LabelHint';

const StyledListItem = styled('div')`
  display: contents;
`;

const StyledListItemColumn = styled('div')`
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};
  padding: ${({ theme }) => theme.spacing(2)};
  min-height: 70px;

  &:first-child {
    padding-left: ${({ theme }) => theme.spacing(2)};
  }
`;

const StyledItemText = styled(StyledListItemColumn)`
  flex-grow: 1;
  display: flex;
  align-items: center;
  column-gap: ${({ theme }) => theme.spacing(1)};
  flex-wrap: wrap;
  justify-content: flex-start;
`;

const StyledItemActions = styled(StyledListItemColumn)`
  display: flex;
  gap: ${({ theme }) => theme.spacing(1)};
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
`;

type BranchModel = components['schemas']['BranchModel'];

type Props = {
  branch: BranchModel;
  onRemove?: (branch: BranchModel) => void;
  onRename?: (branch: BranchModel) => void;
  onSetProtected?: (branch: BranchModel) => void;
  onMergeInto?: () => void;
  onUpdateFrom?: () => void;
};

export const BranchItem: React.FC<React.PropsWithChildren<Props>> = ({
  branch,
  onRemove,
  onRename,
  onSetProtected,
  onMergeInto,
  onUpdateFrom,
}) => {
  const timeDistance = useTimeDistance();
  const formatDate = useDateFormatter();
  const formatDateTime = (date: number) =>
    formatDate(date, { dateStyle: 'long', timeStyle: 'short' });
  const [menuAnchor, setMenuAnchor] = useState<null | HTMLElement>(null);
  const openMenu = Boolean(menuAnchor);
  const upToDate = branch.upToDateWithOrigin;
  const merged = branch.mergedIntoOrigin;
  // A preview left open on a branch that is in sync can only be empty.
  const updatePending =
    !upToDate && Boolean(branch.update && !branch.update.mergedAt);
  const mergePending =
    !merged && Boolean(branch.merge && !branch.merge.mergedAt);

  const handleMenuOpen = (event: React.MouseEvent<HTMLButtonElement>) => {
    setMenuAnchor(event.currentTarget);
  };

  const handleMenuClose = () => setMenuAnchor(null);
  const hasMenuItems =
    Boolean(onRename) ||
    (!branch.isDefault && Boolean(onRemove)) ||
    Boolean(onSetProtected);

  return (
    <StyledListItem data-cy="project-settings-branch-item">
      <StyledItemText data-cy="project-settings-branch-item-name">
        <BranchNameLink name={branch.name} deleted={!branch.active} />
        <Box gap={1} display="flex" alignItems="center">
          {branch.isDefault && <DefaultBranchChip />}
          {branch.isProtected && (
            <LabelHint
              disableInteractive={false}
              title={
                <T
                  keyName="branch_protected_tooltip"
                  params={{
                    a: (
                      <a
                        href={
                          'https://docs.tolgee.io/platform/projects_and_organizations/members'
                        }
                        target={'_blank'}
                        rel="noreferrer"
                      />
                    ),
                  }}
                />
              }
            >
              <ShieldTick
                height={20}
                width={20}
                data-cy="branch-protected-icon"
              />
            </LabelHint>
          )}
          {branch.merge?.mergedAt && (
            <BranchEventChip
              label={
                <T
                  keyName="branch_merge_merged_into_branch"
                  params={{ b: <b />, date: formatDate(branch.merge.mergedAt) }}
                />
              }
              tooltip={
                <T
                  keyName="branch_merge_merged_into_branch_full_text"
                  noWrap
                  params={{
                    b: <b />,
                    branch: branch.merge.targetBranchName,
                    date: formatDateTime(branch.merge.mergedAt),
                  }}
                />
              }
            />
          )}
          {branch.update?.mergedAt && (
            <BranchEventChip
              label={
                <T
                  keyName="branch_updated_from_branch"
                  params={{
                    b: <b />,
                    branch: branch.update.sourceBranchName,
                    date: formatDate(branch.update.mergedAt),
                  }}
                />
              }
              tooltip={
                <T
                  keyName="branch_updated_from_branch_full_text"
                  noWrap
                  params={{
                    b: <b />,
                    branch: branch.update.sourceBranchName,
                    date: formatDateTime(branch.update.mergedAt),
                  }}
                />
              }
            />
          )}
        </Box>
      </StyledItemText>
      <StyledItemText data-cy="project-settings-branch-item-properties">
        {branch.author && (
          <Tooltip title={branch.author.name}>
            <span>
              <AvatarImg
                owner={{
                  name: branch.author.name,
                  avatar: branch.author.avatar,
                  type: 'USER',
                  id: branch.author.id || 0,
                }}
                size={32}
              />
            </span>
          </Tooltip>
        )}
        {branch.createdAt && !branch.isDefault && (
          <Tooltip title={formatDateTime(branch.createdAt)}>
            <span>{timeDistance(branch.createdAt)}</span>
          </Tooltip>
        )}
      </StyledItemText>
      <StyledItemActions>
        {!branch.isDefault && onUpdateFrom && (
          <BranchAction
            pending={updatePending}
            tooltip={
              upToDate ? (
                <T
                  keyName="branch_up_to_date_tooltip"
                  params={{ origin: branch.originBranchName!, b: <b /> }}
                />
              ) : (
                <T
                  keyName="branch_update_from_tooltip"
                  params={{ origin: branch.originBranchName!, b: <b /> }}
                />
              )
            }
            pendingTooltip={<T keyName="branch_update_from_warning_tooltip" />}
          >
            <span>
              <IconButton
                data-cy="project-settings-branches-update-from-button"
                size="medium"
                disabled={upToDate}
                onClick={onUpdateFrom}
              >
                <RefreshCcw01 width={20} height={20} />
              </IconButton>
            </span>
          </BranchAction>
        )}

        {!branch.isDefault && onMergeInto && (
          <BranchAction
            pending={mergePending}
            tooltip={
              merged ? (
                <T
                  keyName="branch_nothing_to_merge_tooltip"
                  params={{ target: branch.originBranchName!, b: <b /> }}
                />
              ) : (
                <T
                  keyName="branch_merge_into_tooltip"
                  params={{ target: branch.originBranchName!, b: <b /> }}
                />
              )
            }
            pendingTooltip={<T keyName="branch_merge_into_warning_tooltip" />}
          >
            <span>
              <IconButton
                data-cy="project-settings-branches-merge-into-button"
                size="medium"
                disabled={merged}
                onClick={onMergeInto}
              >
                <GitMerge width={20} height={20} />
              </IconButton>
            </span>
          </BranchAction>
        )}

        {hasMenuItems && (
          <>
            <IconButton
              data-cy="project-settings-branches-actions-menu"
              size="small"
              onClick={handleMenuOpen}
            >
              <DotsVertical width={20} height={20} />
            </IconButton>
            <Menu
              anchorEl={menuAnchor}
              open={openMenu}
              onClose={handleMenuClose}
            >
              {onRename && branch.active && (
                <MenuItem
                  data-cy="project-settings-branches-rename-button"
                  onClick={() => {
                    handleMenuClose();
                    onRename(branch);
                  }}
                >
                  <T keyName="project_branch_rename" />
                </MenuItem>
              )}
              {onSetProtected && branch.active && (
                <MenuItem
                  data-cy="project-settings-branches-protection-button"
                  data-cy-protect={branch.isProtected ? 'false' : 'true'}
                  onClick={() => {
                    handleMenuClose();
                    onSetProtected(branch);
                  }}
                >
                  {branch.isProtected ? (
                    <T keyName="project_branch_unprotect" />
                  ) : (
                    <T keyName="project_branch_protect" />
                  )}
                </MenuItem>
              )}
              {!branch.isDefault && onRemove && (
                <MenuItem
                  data-cy="project-settings-branches-remove-button"
                  onClick={() => {
                    handleMenuClose();
                    onRemove(branch);
                  }}
                >
                  <Typography color={(theme) => theme.palette.error.main}>
                    <T keyName="branch_merges_delete" />
                  </Typography>
                </MenuItem>
              )}
            </Menu>
          </>
        )}
      </StyledItemActions>
    </StyledListItem>
  );
};
