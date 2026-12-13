import { useEffect, useRef, useState } from 'react';
import {
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { BranchSelect } from 'tg.component/branching/BranchSelect';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { LabelHint } from 'tg.component/common/LabelHint';
import { Select } from 'tg.component/common/Select';
import { StyledInputLabel } from 'tg.component/common/TextField';
import { useProject } from 'tg.hooks/useProject';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';

import { MONOSPACE } from 'tg.ee.module/developer/git/GitFileDiff';
import {
  confirmPushMethod,
  GitPushMethod,
  GitPushMethodField,
} from 'tg.ee.module/developer/git/GitPushMethodField';
import {
  GitBranchArrow,
  GitTolgeeBranchChip,
} from 'tg.ee.module/developer/git/GitTolgeeBranch';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];
type BranchModel = components['schemas']['GitBranchMappingModel'];
type TolgeeBranch = { id: number; name: string };

const LIST_URL = '/v2/projects/{projectId}/git-repositories';

type Props = {
  connection: ConnectionModel;
  /** The row to configure. Without it the dialog adds a branch. */
  branch?: BranchModel;
  onClose: () => void;
};

export const GitBranchDialog = ({ connection, branch, onClose }: Props) => {
  const { t } = useTranslate();
  const project = useProject();
  const messaging = useMessage();

  const [tolgeeBranch, setTolgeeBranch] = useState<TolgeeBranch | undefined>(
    branch?.tolgeeBranchId && branch.tolgeeBranchName
      ? { id: branch.tolgeeBranchId, name: branch.tolgeeBranchName }
      : undefined
  );
  const [gitBranch, setGitBranch] = useState(branch?.gitBranch ?? '');
  const [pushMethod, setPushMethod] = useState<GitPushMethod>(
    branch?.pushMethod ?? 'PULL_REQUEST'
  );
  const picked = useRef(Boolean(branch));

  const branchesLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/available-repositories/{repositoryId}/branches',
    method: 'get',
    path: { projectId: project.id, repositoryId: connection.repositoryId },
    query: {
      provider: connection.provider,
      accessTokenId: connection.accessToken?.id,
    },
    // Said under the field, where the list is missed.
    fetchOptions: { disableAutoErrorHandle: true },
  });

  const others = connection.branches.filter((b) => b.id !== branch?.id);
  const taken = others.map((b) => b.gitBranch);
  const free = (branchesLoadable.data?.map((b) => b.name) ?? []).filter(
    (name) => !taken.includes(name)
  );
  const options = gitBranch && !free.includes(gitBranch) ? [gitBranch] : [];

  // A feature usually has the same name in both places.
  useEffect(() => {
    if (picked.current || !tolgeeBranch) return;
    setGitBranch(free.includes(tolgeeBranch.name) ? tolgeeBranch.name : '');
  }, [tolgeeBranch?.id, branchesLoadable.data]);

  const addMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}/branches',
    method: 'post',
    invalidatePrefix: LIST_URL,
  });
  const changeMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}/branches/{branchMappingId}',
    method: 'put',
    invalidatePrefix: LIST_URL,
  });

  const isProtected =
    branchesLoadable.data?.find((b) => b.name === gitBranch)?.isProtected ??
    false;

  function submit() {
    const path = { projectId: project.id, connectionId: connection.id };
    if (branch) {
      // With another Git branch the row starts again, and its pull request stays as it is.
      const kept = branch.gitBranch === gitBranch ? branch : undefined;
      confirmPushMethod(connection.provider, kept, pushMethod, () =>
        changeMutation.mutate(
          {
            path: { ...path, branchMappingId: branch.id },
            content: { 'application/json': { gitBranch, pushMethod } },
          },
          { onSuccess: onClose }
        )
      );
      return;
    }
    addMutation.mutate(
      {
        path,
        content: {
          'application/json': {
            tolgeeBranchId: tolgeeBranch!.id,
            gitBranch,
            pushMethod,
          },
        },
      },
      {
        onSuccess() {
          onClose();
          messaging.success(
            <T keyName="git_branch_added" defaultValue="Branch added" />
          );
        },
      }
    );
  }

  return (
    <Dialog
      open
      onClose={onClose}
      maxWidth="xs"
      fullWidth
      data-cy="git-branch-dialog"
    >
      <DialogTitle>
        {branch
          ? t('git_branch_configure_title', 'Configure branch')
          : t('git_branch_add_title', 'Add branch')}
      </DialogTitle>
      <DialogContent>
        <StyledInputLabel sx={{ mb: 0.5 }}>
          <LabelHint
            title={t(
              'git_branch_hint',
              'Translations from the Tolgee branch go to this Git branch in {repository}.',
              { repository: connection.repositoryFullName }
            )}
          >
            {t('git_branch_label', 'Branch')}
          </LabelHint>
        </StyledInputLabel>
        <Box display="flex" alignItems="center" gap={1.5}>
          {branch ? (
            <GitTolgeeBranchChip
              name={branch.tolgeeBranchName ?? ''}
              size="default"
              hint={t(
                'git_branch_tolgee_fixed',
                'The Tolgee branch of this row cannot be changed here'
              )}
            />
          ) : (
            <BranchSelect
              branch={tolgeeBranch?.id}
              hideDefault
              hiddenIds={others.map((b) => b.tolgeeBranchId ?? 0)}
              onSelect={setTolgeeBranch}
              onDefaultValue={setTolgeeBranch}
            />
          )}
          <GitBranchArrow />
          <Box flexGrow={1} minWidth={0} display="grid">
            <Select
              value={gitBranch}
              onChange={(e) => {
                picked.current = true;
                setGitBranch(e.target.value as string);
              }}
              minHeight={false}
              displayEmpty
              sx={{ '& .MuiSelect-select': { fontFamily: MONOSPACE } }}
              data-cy="git-branch-dialog-git-branch"
              data-cy-branch={gitBranch}
            >
              {[...options, ...free].map((name) => (
                <MenuItem
                  key={name}
                  value={name}
                  sx={{ fontFamily: MONOSPACE }}
                  data-cy="git-branch-dialog-git-branch-item"
                  data-cy-branch={name}
                >
                  {name}
                </MenuItem>
              ))}
            </Select>
          </Box>
        </Box>
        {branchesLoadable.isError && (
          <Typography variant="caption" color="text.secondary">
            {t(
              'git_connect_branches_error',
              'Could not load the branches from {provider, select, GITLAB {GitLab} other {GitHub}}.',
              { provider: connection.provider }
            )}
          </Typography>
        )}
        <Box display="grid" mt={2.5}>
          <GitPushMethodField
            value={pushMethod}
            onChange={setPushMethod}
            gitBranch={gitBranch}
            isProtected={isProtected}
          />
        </Box>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} data-cy="git-branch-dialog-cancel">
          {t('global_cancel_button')}
        </Button>
        <LoadingButton
          color="primary"
          variant="contained"
          onClick={submit}
          loading={addMutation.isLoading || changeMutation.isLoading}
          disabled={!tolgeeBranch || !gitBranch}
          data-cy="git-branch-dialog-submit"
        >
          {branch
            ? t('global_form_save', 'Save')
            : t('git_branch_add_submit', 'Add')}
        </LoadingButton>
      </DialogActions>
    </Dialog>
  );
};
