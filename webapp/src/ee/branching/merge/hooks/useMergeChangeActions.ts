import { useState } from 'react';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import {
  BranchMergeChangeModel,
  BranchMergeChangeType,
  BranchMergeConflictModel,
} from 'tg.ee.module/branching/merge/types';

type Props = {
  projectId: number;
  mergeId: number;
  previewVersion: number | undefined;
  refetchPreview: () => Promise<unknown>;
  refetchAfterOwnRowChange: (
    versionBefore: number,
    changeId: number
  ) => Promise<unknown>;
};

export const useMergeChangeActions = ({
  projectId,
  mergeId,
  previewVersion,
  refetchPreview,
  refetchAfterOwnRowChange,
}: Props) => {
  const resolveMutation = useApiMutation({
    url: '/v2/projects/{projectId}/branches/merge/{mergeId}/resolve',
    method: 'put',
  });

  const resolveAllMutation = useApiMutation({
    url: '/v2/projects/{projectId}/branches/merge/{mergeId}/resolve-all',
    method: 'put',
  });

  const excludeMutation = useApiMutation({
    url: '/v2/projects/{projectId}/branches/merge/{mergeId}/exclude',
    method: 'put',
  });

  const [isSaving, setIsSaving] = useState(false);

  const path = { projectId, mergeId };

  // An action fails when somebody else changed the preview, so the current state is needed in both cases.
  const runAndRefetch = async (
    action: () => Promise<unknown>,
    changeId?: number
  ) => {
    const versionBefore = previewVersion;
    setIsSaving(true);
    try {
      const succeeded = await action().then(
        () => true,
        () => false
      );
      if (succeeded && changeId !== undefined && versionBefore !== undefined) {
        await refetchAfterOwnRowChange(versionBefore, changeId);
        return;
      }
      await refetchPreview();
    } finally {
      setIsSaving(false);
    }
  };

  const handleResolve = (
    conflict: BranchMergeConflictModel,
    resolve: 'SOURCE' | 'TARGET'
  ) =>
    runAndRefetch(
      () =>
        resolveMutation.mutateAsync({
          path,
          content: { 'application/json': { changeId: conflict.id, resolve } },
        }),
      conflict.id
    );

  const handleResolveAll = (resolve: 'SOURCE' | 'TARGET') =>
    runAndRefetch(() =>
      resolveAllMutation.mutateAsync({
        path,
        content: { 'application/json': { resolve } },
      })
    );

  const handleSetExcluded = (
    change: BranchMergeChangeModel,
    excluded: boolean
  ) =>
    runAndRefetch(
      () =>
        excludeMutation.mutateAsync({
          path,
          content: {
            'application/json': { changeIds: [change.id], excluded },
          },
        }),
      change.id
    );

  const handleSetTypeExcluded = (
    type: BranchMergeChangeType,
    excluded: boolean
  ) =>
    runAndRefetch(() =>
      excludeMutation.mutateAsync({
        path,
        content: { 'application/json': { type, excluded } },
      })
    );

  return {
    handleResolve,
    handleResolveAll,
    handleSetExcluded,
    handleSetTypeExcluded,
    isSaving,
  };
};
