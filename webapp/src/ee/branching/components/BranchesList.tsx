import React, { useState } from 'react';
import { Box, Button, styled, Typography } from '@mui/material';
import { T } from '@tolgee/react';
import { useProject } from 'tg.hooks/useProject';
import { Plus } from '@untitled-ui/icons-react';
import { BranchItem } from 'tg.ee.module/branching/components/BranchItem';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { PaginatedHateoasList } from 'tg.component/common/list/PaginatedHateoasList';
import { components } from 'tg.service/apiSchema.generated';
import { BranchModal } from 'tg.ee.module/branching/components/BranchModal';
import { BranchFormValues } from 'tg.ee.module/branching/components/BranchForm';
import { confirmation } from 'tg.hooks/confirmation';
import { BranchRenameModal } from 'tg.ee.module/branching/components/BranchRenameModal';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { BranchProgressModal } from 'tg.ee.module/branching/components/BranchProgressModal';
import { confirmProtected } from 'tg.ee.module/branching/components/utils/branchConfirmations';
import { useBranchPreviewActions } from 'tg.ee.module/branching/merge/hooks/useBranchPreviewActions';

const TableGrid = styled('div')`
  display: grid;
  grid-template-columns: 1fr auto auto;
`;

type BranchModel = components['schemas']['BranchModel'];

export const BranchesList = () => {
  const project = useProject();
  const { satisfiesPermission } = useProjectPermissions();

  const [addBranchOpen, setAddBranchOpen] = useState(false);
  const [page, setPage] = useState(0);
  const [renameBranch, setRenameBranch] = useState<BranchModel | null>(null);

  const canManageBranches = satisfiesPermission('branch.management');
  const { handleMergeInto, handleUpdateFrom, isCreatingPreview } =
    useBranchPreviewActions(project.id);

  const createMutation = useApiMutation({
    url: '/v2/projects/{projectId}/branches',
    method: 'post',
    invalidatePrefix: '/v2/projects/{projectId}/branches',
  });

  const deleteMutation = useApiMutation({
    url: '/v2/projects/{projectId}/branches/{branchId}',
    method: 'delete',
    invalidatePrefix: '/v2/projects/{projectId}/branches',
  });

  const renameMutation = useApiMutation({
    url: '/v2/projects/{projectId}/branches/{branchId}',
    method: 'post',
    invalidatePrefix: '/v2/projects/{projectId}/branches',
  });

  const setProtectedMutation = useApiMutation({
    url: '/v2/projects/{projectId}/branches/{branchId}/protected',
    method: 'post',
    invalidatePrefix: '/v2/projects/{projectId}/branches',
  });

  const createBranchSubmit = async (values: BranchFormValues) => {
    setAddBranchOpen(false);
    await createMutation.mutateAsync({
      path: { projectId: project.id },
      content: {
        'application/json': {
          ...values,
        },
      },
    });
  };

  const deleteBranch = async (branch: BranchModel) => {
    confirmation({
      message: (
        <T
          keyName="project_branch_delete_confirmation"
          params={{ branchName: branch.name, b: <b /> }}
        />
      ),
      confirmButtonText: <T keyName="confirmation_dialog_delete" />,
      async onConfirm() {
        await deleteMutation.mutateAsync({
          path: { projectId: project.id, branchId: branch.id },
        });
      },
    });
  };

  const handleRenameSubmit = async (name: string) => {
    if (!renameBranch) return;
    await renameMutation.mutateAsync({
      path: { projectId: project.id, branchId: renameBranch.id },
      content: { 'application/json': { name } },
    });
    setRenameBranch(null);
  };

  const handleSetProtected = async (branch: BranchModel) => {
    const willProtect = !branch.isProtected;

    confirmProtected({
      branchName: branch.name,
      willProtect,
      onConfirm: async () => {
        await setProtectedMutation.mutateAsync({
          path: { projectId: project.id, branchId: branch.id },
          content: { 'application/json': { isProtected: willProtect } },
        });
      },
    });
  };

  const branchesLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/branches',
    method: 'get',
    path: { projectId: project.id },
    query: {
      size: 25,
      page: page,
    },
  });

  return (
    <Box mb={6}>
      <Box>
        <Box
          mt={4}
          mb={3}
          display="flex"
          justifyContent="space-between"
          alignItems="center"
        >
          <Typography variant="h4">
            <T keyName="branches_title" />
          </Typography>
          {canManageBranches && (
            <Button
              color="primary"
              variant="contained"
              startIcon={<Plus width={19} height={19} />}
              onClick={() => setAddBranchOpen(true)}
              data-cy="project-settings-branches-add"
            >
              <T keyName="project_branches_add_button" />
            </Button>
          )}
        </Box>

        <PaginatedHateoasList
          loadable={branchesLoadable}
          onPageChange={setPage}
          listComponent={TableGrid}
          data-cy="project-settings-labels-list"
          emptyPlaceholder={
            <Box m={2} display="flex" justifyContent="center">
              <Typography color="textSecondary">
                <T keyName="project_settings_no_labels_yet" />
              </Typography>
            </Box>
          }
          renderItem={(l: BranchModel) => (
            <BranchItem
              branch={l}
              onRemove={canManageBranches ? deleteBranch : undefined}
              onRename={
                canManageBranches
                  ? (branch) => setRenameBranch(branch)
                  : undefined
              }
              onSetProtected={
                canManageBranches ? handleSetProtected : undefined
              }
              onMergeInto={
                canManageBranches ? () => handleMergeInto(l) : undefined
              }
              onUpdateFrom={
                canManageBranches && l.originBranchId
                  ? () => handleUpdateFrom(l)
                  : undefined
              }
            />
          )}
        />
      </Box>
      {branchesLoadable.data && (
        <>
          <BranchModal
            open={addBranchOpen}
            close={() => setAddBranchOpen(false)}
            submit={createBranchSubmit}
          />
          {renameBranch && (
            <BranchRenameModal
              open={Boolean(renameBranch)}
              initialName={renameBranch.name}
              onSubmit={handleRenameSubmit}
              onClose={() => setRenameBranch(null)}
            />
          )}
          <BranchProgressModal
            open={createMutation.isLoading}
            title={<T keyName="branch_creating_title" />}
            message={<T keyName="branch_creating_message" />}
          />
          <BranchProgressModal
            open={isCreatingPreview}
            title={<T keyName="branch_merge_creating_title" />}
            message={<T keyName="branch_merge_creating_message" />}
          />
        </>
      )}
    </Box>
  );
};
