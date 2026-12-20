import React, { useState } from 'react';
import { T } from '@tolgee/react';
import { useHistory } from 'react-router-dom';

import { LINKS } from 'tg.constants/links';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { components } from 'tg.service/apiSchema.generated';
import { apiSchemaHttpService } from 'tg.service/http/ApiSchemaHttpService';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { countAllChanges } from 'tg.ee.module/branching/merge/mergeChangeCounts';
import { hasApiOnlyFilter } from 'tg.ee.module/branching/merge/mergeFilterVisibility';

type BranchModel = components['schemas']['BranchModel'];
type BranchMergeRefModel = components['schemas']['BranchMergeRefModel'];
type DryRunMergeBranchRequest =
  components['schemas']['DryRunMergeBranchRequest'];

const canReopen = (
  preview: BranchMergeRefModel,
  { isUpdate }: { isUpdate: boolean }
) => !preview.mergedAt && !hasApiOnlyFilter(preview.filters, isUpdate);

export const useBranchPreviewActions = (projectId: number) => {
  const history = useHistory();
  const messaging = useMessage();
  const [isPreparingPreview, setIsPreparingPreview] = useState(false);

  const createMergeMutation = useApiMutation({
    url: '/v2/projects/{projectId}/branches/merge/preview',
    method: 'post',
  });

  const deleteMergeMutation = useApiMutation({
    url: '/v2/projects/{projectId}/branches/merge/{mergeId}',
    method: 'delete',
    invalidatePrefix: '/v2/projects/{projectId}/branches',
  });

  const openPreview = (mergeId: number) => {
    history.push(LINKS.PROJECT_BRANCHES_MERGE.build({ projectId, mergeId }));
  };

  const createPreview = async (values: DryRunMergeBranchRequest) => {
    const response = await createMergeMutation.mutateAsync({
      path: { projectId },
      content: {
        'application/json': {
          sourceBranchId: values.sourceBranchId,
          targetBranchId: values.targetBranchId,
        },
      },
    });
    return response.id;
  };

  const mightHaveChanges = async (mergeId: number) => {
    try {
      const preview = await apiSchemaHttpService.schemaRequest(
        '/v2/projects/{projectId}/branches/merge/{mergeId}/preview',
        'get'
      )({ path: { projectId, mergeId } });
      return countAllChanges(preview) > 0;
    } catch {
      return true;
    }
  };

  const openNewPreviewUnlessEmpty = async (
    values: DryRunMergeBranchRequest,
    emptyMessage: React.ReactNode
  ) => {
    setIsPreparingPreview(true);
    try {
      const mergeId = await createPreview(values);
      if (await mightHaveChanges(mergeId)) {
        openPreview(mergeId);
        return;
      }
      await deleteMergeMutation.mutateAsync({ path: { projectId, mergeId } });
      messaging.success(<span>{emptyMessage}</span>);
    } finally {
      setIsPreparingPreview(false);
    }
  };

  const handleMergeInto = (branch: BranchModel) => {
    if (branch.merge && canReopen(branch.merge, { isUpdate: false })) {
      openPreview(branch.merge.id);
      return;
    }
    openNewPreviewUnlessEmpty(
      { sourceBranchId: branch.id },
      <T
        keyName="branch_merge_nothing_to_merge"
        params={{
          target: branch.originBranchName!,
          source: branch.name,
          b: <b />,
        }}
      />
    );
  };

  const handleUpdateFrom = (branch: BranchModel) => {
    if (branch.update && canReopen(branch.update, { isUpdate: true })) {
      openPreview(branch.update.id);
      return;
    }
    openNewPreviewUnlessEmpty(
      { sourceBranchId: branch.originBranchId!, targetBranchId: branch.id },
      <T
        keyName="branch_up_to_date_message"
        params={{
          branch: branch.name,
          origin: branch.originBranchName!,
          b: <b />,
        }}
      />
    );
  };

  return {
    handleMergeInto,
    handleUpdateFrom,
    isCreatingPreview: isPreparingPreview,
  };
};
