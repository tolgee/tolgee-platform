import { useMemo } from 'react';
import {
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  styled,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { BoxLoading } from 'tg.component/common/BoxLoading';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { useProject } from 'tg.hooks/useProject';
import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';

import { GitBranchChip } from './GitBranchChip';
import { useGitErrorTranslation } from './gitConnect';
import { buildGitFileDiff } from './gitDiff';
import {
  GitFileDiff,
  MONOSPACE,
  StyledAdded,
  StyledRemoved,
} from './GitFileDiff';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];
type BranchModel = components['schemas']['GitBranchMappingModel'];

const StyledHeader = styled('div')`
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(1, 1.5)};
  padding: ${({ theme }) => theme.spacing(0, 3, 1.75)};
  ${({ theme }) => theme.typography.body2};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

const StyledTarget = styled('span')`
  min-width: 0;
  max-width: 420px;

  & .MuiChip-root {
    max-width: 100%;
  }
`;

const StyledSummary = styled('div')`
  display: flex;
  align-items: baseline;
  gap: ${({ theme }) => theme.spacing(1.5)};
  margin-left: auto;
  padding-right: calc(${({ theme }) => theme.spacing(1.5)} + 1px);
  white-space: nowrap;
`;

const StyledTotals = styled('span')`
  display: flex;
  gap: ${({ theme }) => theme.spacing(1.25)};
  font-family: ${MONOSPACE};
`;

const StyledNote = styled('div')`
  padding: ${({ theme }) => theme.spacing(1.25, 3)};
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider};
  ${({ theme }) => theme.typography.body2};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

type Props = {
  connection: ConnectionModel;
  branch: BranchModel;
  pushLabel: string;
  isPushing: boolean;
  withPushButton: boolean;
  onPush: () => void;
  onClose: () => void;
};

export const GitPreviewDialog = ({
  connection,
  branch,
  pushLabel,
  isPushing,
  withPushButton,
  onPush,
  onClose,
}: Props) => {
  const { t } = useTranslate();
  const translateGitError = useGitErrorTranslation();
  const project = useProject();

  const previewLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}/branches/{branchMappingId}/preview',
    method: 'get',
    path: {
      projectId: project.id,
      connectionId: connection.id,
      branchMappingId: branch.id,
    },
    options: { cacheTime: 0 },
    fetchOptions: {
      disableAutoErrorHandle: true,
      disableErrorNotification: true,
    },
  });

  const preview = previewLoadable.data;
  const diffs = useMemo(
    () => (preview?.files ?? []).map(buildGitFileDiff),
    [preview]
  );
  const added = diffs.reduce((sum, diff) => sum + diff.added, 0);
  const removed = diffs.reduce((sum, diff) => sum + diff.removed, 0);

  return (
    <Dialog
      open
      onClose={onClose}
      maxWidth="md"
      fullWidth
      data-cy="git-preview-dialog"
    >
      <DialogTitle sx={{ pb: 1 }}>
        {t('git_preview_title', 'Preview changes')}
      </DialogTitle>
      <StyledHeader>
        <StyledTarget data-cy="git-preview-target">
          <GitBranchChip
            name={`${connection.repositoryFullName}:${branch.gitBranch}`}
          />
        </StyledTarget>
        {preview && diffs.length > 0 && (
          <StyledSummary data-cy="git-preview-summary">
            <span>
              <T
                keyName="git_preview_files"
                defaultValue="{count, plural, one {# file changed} other {# files changed}}"
                params={{ count: diffs.length }}
              />
            </span>
            <StyledTotals>
              <StyledAdded>+{added}</StyledAdded>
              <StyledRemoved>−{removed}</StyledRemoved>
            </StyledTotals>
          </StyledSummary>
        )}
      </StyledHeader>
      <DialogContent dividers>
        {previewLoadable.isLoading && <BoxLoading />}
        {previewLoadable.error && (
          <Box color="error.main" data-cy="git-preview-error">
            {translateGitError(
              previewLoadable.error.code ?? '',
              previewLoadable.error.params
            )}
          </Box>
        )}
        {preview && diffs.length === 0 && (
          <Box color="text.secondary" data-cy="git-preview-empty">
            <T keyName="git_preview_empty" defaultValue="Nothing to push." />
          </Box>
        )}
        <Box display="grid" gap={2}>
          {diffs.map((diff) => (
            <GitFileDiff key={diff.file.path} diff={diff} />
          ))}
        </Box>
      </DialogContent>
      {preview && connection.pushKeys === 'EXISTING' && (
        <StyledNote data-cy="git-preview-existing-keys">
          <T
            keyName="git_preview_existing_keys"
            defaultValue="Only keys that are already in the repository files are updated."
          />
        </StyledNote>
      )}
      <DialogActions>
        <Button onClick={onClose} data-cy="git-preview-close-button">
          {t('global_close_button', 'Close')}
        </Button>
        {diffs.length > 0 && withPushButton && (
          <LoadingButton
            variant="contained"
            color="primary"
            onClick={onPush}
            loading={isPushing}
            data-cy="git-preview-push-button"
          >
            {pushLabel}
          </LoadingButton>
        )}
      </DialogActions>
    </Dialog>
  );
};
