import { useEffect, useRef } from 'react';
import { useQueryClient } from 'react-query';
import { apiSchemaHttpService } from 'tg.service/http/ApiSchemaHttpService';
import {
  useApiInfiniteQuery,
  useApiMutation,
  useApiQuery,
} from 'tg.service/http/useQueryApi';
import {
  BranchMergeChangeModel,
  BranchMergeChangeType,
} from 'tg.ee.module/branching/merge/types';

const CHANGES_URL = '/v2/projects/{projectId}/branches/merge/{mergeId}/changes';

export const useMergeData = (
  projectId: number,
  mergeId: number,
  selectedTab: BranchMergeChangeType
) => {
  const queryClient = useQueryClient();

  const previewLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/branches/merge/{mergeId}/preview',
    method: 'get',
    path: { projectId, mergeId },
  });

  const changesLoadable = useApiInfiniteQuery({
    url: CHANGES_URL,
    method: 'get',
    path: { projectId, mergeId },
    query: { size: 10, type: selectedTab },
    options: {
      enabled: Boolean(previewLoadable.data),
      keepPreviousData: true,
      staleTime: 60000, // 1 minute - prevent refetch on tab switch
      getNextPageParam: (lastPage) => {
        if (
          lastPage.page &&
          lastPage.page.number! < lastPage.page.totalPages! - 1
        ) {
          return {
            path: { projectId, mergeId },
            query: {
              size: 10,
              page: lastPage.page.number! + 1,
              type: selectedTab,
            },
          } as const;
        }
        return undefined;
      },
    },
  });

  const applyMutation = useApiMutation({
    url: '/v2/projects/{projectId}/branches/merge/{mergeId}/apply',
    method: 'post',
  });

  const refreshPreviewMutation = useApiMutation({
    url: '/v2/projects/{projectId}/branches/merge/{mergeId}/refresh',
    method: 'post',
  });

  const refetchPreview = () => previewLoadable.refetch({ cancelRefetch: true });

  // The list has to show the same version of the preview as the counts, whoever changed it.
  const previewVersion = previewLoadable.data?.previewVersion;
  const listedVersion = useRef<number>();
  useEffect(() => {
    if (previewVersion === undefined) return;
    if (previewVersion === listedVersion.current) return;
    const isFirst = listedVersion.current === undefined;
    listedVersion.current = previewVersion;
    queryClient.invalidateQueries(
      [CHANGES_URL, { projectId, mergeId }],
      {},
      { cancelRefetch: !isFirst }
    );
  }, [previewVersion]);

  const refetchChange = async (changeId: number) => {
    const updatedChange = await apiSchemaHttpService.schemaRequest(
      '/v2/projects/{projectId}/branches/merge/{mergeId}/changes/{changeId}',
      'get'
    )({ path: { projectId, mergeId, changeId } });

    const queryKey = [
      CHANGES_URL,
      { projectId, mergeId },
      { size: 10, type: selectedTab },
    ];
    queryClient.setQueryData(queryKey, (oldData: any) => {
      if (!oldData?.pages) return oldData;
      return {
        ...oldData,
        pages: oldData.pages.map((page: any) => ({
          ...page,
          _embedded: {
            ...page._embedded,
            branchMergeChanges: page._embedded?.branchMergeChanges?.map(
              (change: any) => (change.id === changeId ? updatedChange : change)
            ),
          },
        })),
      };
    });
  };

  // When the preview grew by exactly one version, only the user's own action changed it, so one row is enough.
  const refetchAfterOwnRowChange = async (
    versionBefore: number,
    changeId: number
  ) => {
    const ownVersion = versionBefore + 1;
    listedVersion.current = ownVersion;
    const { data, isError } = await refetchPreview();
    if (isError) {
      queryClient.invalidateQueries([CHANGES_URL, { projectId, mergeId }]);
      return;
    }
    if (data?.previewVersion !== ownVersion) return;
    await refetchChange(changeId).catch(() =>
      queryClient.invalidateQueries([CHANGES_URL, { projectId, mergeId }])
    );
  };

  const changes: BranchMergeChangeModel[] =
    changesLoadable.data?.pages.flatMap(
      (p: any) => p._embedded?.branchMergeChanges ?? []
    ) ?? [];

  return {
    previewLoadable,
    refetchPreview,
    refetchAfterOwnRowChange,
    merge: previewLoadable.data,
    changesLoadable,
    changes,
    applyMutation,
    refreshPreviewMutation,
  };
};
