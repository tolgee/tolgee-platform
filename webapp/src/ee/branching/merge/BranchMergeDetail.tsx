import React, { FC, useEffect, useRef, useState } from 'react';
import {
  Box,
  Button,
  Checkbox,
  CircularProgress,
  FormControlLabel,
  Portal,
  styled,
  Alert,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { useHistory, useParams } from 'react-router-dom';
import { useInView } from 'react-intersection-observer';

import { LINKS, PARAMS } from 'tg.constants/links';
import { useProject } from 'tg.hooks/useProject';
import { useMergeTabs } from 'tg.ee.module/branching/merge/hooks/useMergeTabs';
import { useMergeData } from 'tg.ee.module/branching/merge/hooks/useMergeData';
import { useMergeChangeActions } from 'tg.ee.module/branching/merge/hooks/useMergeChangeActions';
import { MergeHeader } from 'tg.ee.module/branching/merge/components/MergeHeader';
import { ChangesTabs } from 'tg.ee.module/branching/merge/components/changes/ChangesTabs';
import { ChangeList } from 'tg.ee.module/branching/merge/components/changes/ChangeList';
import {
  BranchMergeChangeType,
  BranchMergeFilters,
} from 'tg.ee.module/branching/merge/types';
import { BaseProjectView } from 'tg.views/projects/BaseProjectView';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { MENU_WIDTH } from 'tg.views/projects/projectMenu/SideMenu';
import { confirmation } from 'tg.hooks/confirmation';
import { BranchProgressModal } from 'tg.ee.module/branching/components/BranchProgressModal';

type RouteParams = {
  mergeId: string;
};

const StyledDetail = styled(Box)`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.spacing(2)};
`;

const StyledFloatingActions = styled(Box)`
  position: fixed;
  bottom: 0;
  left: 0;
  width: 100%;
  z-index: ${({ theme }) => theme.zIndex.drawer};
  display: flex;
  justify-content: center;
  pointer-events: none;
`;

const StyledFloatingActionsInner = styled(Box)`
  pointer-events: all;
  background: ${({ theme }) => theme.palette.background.paper};
  box-shadow: 0 -6px 12px rgba(0, 0, 0, 0.15);
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
`;

export const BranchMergeDetail: FC<React.PropsWithChildren<unknown>> = () => {
  const { t } = useTranslate();
  const project = useProject();
  const messaging = useMessage();
  const history = useHistory();
  const { mergeId } = useParams<RouteParams>();
  const numericMergeId = Number(mergeId);
  const userSelectedTab = useRef(false);
  const { ref: actionsRef, inView: actionsInView } = useInView({
    rootMargin: '0px',
    threshold: 0.1,
  });

  const [selectedTab, setSelectedTab] =
    useState<BranchMergeChangeType>('CONFLICT');
  const [deleteBranchAfterMerge, setDeleteBranchAfterMerge] = useState(false);

  const labels = {
    ADD: t('branch_merges_additions'),
    UPDATE: t('branch_merges_modifications'),
    DELETE: t('branch_merges_deletions'),
    CONFLICT: t('branch_merges_conflicts_title'),
  } as const;

  const {
    previewLoadable,
    refetchPreview,
    refetchAfterAction,
    merge,
    changesLoadable,
    changes,
    applyMutation,
    refreshPreviewMutation,
  } = useMergeData(project.id, numericMergeId, selectedTab);

  const {
    handleResolve,
    handleResolveAll,
    handleSetExcluded,
    handleSetTypeExcluded,
    isSaving,
  } = useMergeChangeActions({
    projectId: project.id,
    mergeId: numericMergeId,
    previewVersion: merge?.previewVersion,
    refetchAfterAction,
  });

  const { tabs } = useMergeTabs(
    merge,
    labels,
    selectedTab,
    setSelectedTab,
    userSelectedTab.current
  );
  const currentTab = tabs.find((tab) => tab.key === selectedTab);

  useEffect(() => {
    userSelectedTab.current = false;
    setSelectedTab('CONFLICT');
  }, [numericMergeId]);

  const refreshMerge = async (filters?: BranchMergeFilters) => {
    await refreshPreviewMutation.mutateAsync({
      path: { projectId: project.id, mergeId: numericMergeId },
      content: { 'application/json': { filters } },
    });
    await refetchPreview();
  };

  useEffect(() => {
    if (
      merge?.outdated &&
      !merge.mergedAt &&
      !refreshPreviewMutation.isLoading
    ) {
      refreshMerge();
    }
  }, [merge?.outdated]);

  const canDeleteBranch =
    Boolean(merge?.canDeleteSourceBranch) && !merge?.isSelective;
  const willDeleteBranch = canDeleteBranch && deleteBranchAfterMerge;

  const applyMerge = async () => {
    const request = {
      path: { projectId: project.id, mergeId: numericMergeId },
      content: {
        'application/json': {
          deleteBranch: willDeleteBranch,
          previewVersion: merge!.previewVersion,
        },
      },
    };
    try {
      await applyMutation.mutateAsync(request);
    } catch {
      // Somebody else may have changed the preview, so show its current state.
      refetchPreview();
      return;
    }
    messaging.success(
      merge?.isUpdate ? (
        <T keyName="branch_update_apply_success" />
      ) : (
        <T keyName="branch_merges_apply_success" />
      )
    );
    history.push(
      LINKS.PROJECT_TRANSLATIONS_WITH_BRANCH.build({
        [PARAMS.PROJECT_ID]: project.id,
        [PARAMS.BRANCH]: merge!.targetBranchName,
      })
    );
  };

  const handleApply = async () => {
    if (willDeleteBranch && (merge?.uncompletedTasksCount ?? 0) > 0) {
      confirmation({
        message: (
          <T
            keyName="branch_merges_uncompleted_tasks_confirmation"
            params={{ value: merge?.uncompletedTasksCount, b: <b /> }}
          />
        ),
        title: (
          <T keyName="branch_merges_uncompleted_tasks_confirmation_title" />
        ),
        confirmButtonText: <T keyName="branch_merges_apply_button" />,
        onConfirm: applyMerge,
      });
      return;
    }
    await applyMerge();
  };

  const handleFiltersChange = (filters: BranchMergeFilters) => {
    userSelectedTab.current = true;
    refreshMerge(filters);
  };

  const handleTabSelect = (tab: BranchMergeChangeType) => {
    userSelectedTab.current = true;
    setSelectedTab(tab);
  };

  const totalChanges = merge
    ? merge.keyAdditionsCount +
      merge.keyModificationsCount +
      merge.keyDeletionsCount +
      merge.keyUnresolvedConflictsCount +
      merge.keyResolvedConflictsCount
    : 0;

  const totalWithExcluded = totalChanges + (merge?.keyExcludedCount ?? 0);

  const isOutdated = merge?.outdated;

  const isRefreshing =
    refreshPreviewMutation.isLoading ||
    previewLoadable.isFetching ||
    (changesLoadable.isFetching && !changesLoadable.isFetchingNextPage);

  const readyToMerge =
    totalChanges > 0 &&
    merge?.keyUnresolvedConflictsCount === 0 &&
    !isOutdated &&
    !isRefreshing &&
    !isSaving;

  const actionControls = (
    <>
      {canDeleteBranch && (
        <FormControlLabel
          control={
            <Checkbox
              size="small"
              checked={deleteBranchAfterMerge}
              onChange={(event) =>
                setDeleteBranchAfterMerge(event.target.checked)
              }
              data-cy="project-branch-merge-delete-branch-checkbox"
            />
          }
          label={
            <T
              keyName="branch_merge_delete_branch_after_merge"
              params={{ b: <b />, branch: merge?.sourceBranchName }}
            />
          }
        />
      )}
      <Box display="flex" columnGap={2} alignItems="center" ml="auto">
        <Typography
          color="textSecondary"
          data-cy="project-branch-merge-included-count"
          data-cy-included={totalChanges}
          data-cy-total={totalWithExcluded}
        >
          <T
            keyName="branch_merge_included_count"
            params={{ included: totalChanges, total: totalWithExcluded }}
          />
        </Typography>
        <Button
          variant="outlined"
          color="primary"
          data-cy="project-branch-merge-cancel"
          onClick={() =>
            history.push(
              LINKS.PROJECT_BRANCHES.build({
                [PARAMS.PROJECT_ID]: project.id,
              })
            )
          }
        >
          <T keyName="branch_merge_cancel_button" />
        </Button>
        <Button
          variant="contained"
          color="primary"
          data-cy="project-branch-merge-apply"
          onClick={handleApply}
          disabled={!readyToMerge || applyMutation.isLoading}
        >
          {merge?.isUpdate ? (
            <T keyName="branch_update_apply_button" />
          ) : (
            <T keyName="branch_merges_apply_button" />
          )}
        </Button>
      </Box>
    </>
  );

  return (
    <BaseProjectView
      maxWidth={1200}
      windowTitle={
        merge?.isUpdate ? t('branches_update_title') : t('branch_merges_title')
      }
      navigation={[
        [
          t('branches_title'),
          LINKS.PROJECT_BRANCHES.build({ [PARAMS.PROJECT_ID]: project.id }),
        ],
      ]}
    >
      {previewLoadable.isLoading ? (
        <CircularProgress />
      ) : (
        merge && (
          <StyledDetail>
            <MergeHeader
              merge={merge}
              onFiltersChange={handleFiltersChange}
              filtersBusy={isRefreshing || isSaving}
              willDeleteBranch={willDeleteBranch}
            />

            {isOutdated && (
              <Box mt={1}>
                <Alert severity="warning">
                  <T keyName="branch_merges_status_outdated" />
                </Alert>
              </Box>
            )}

            {totalWithExcluded > 0 && (
              <ChangesTabs
                tabs={tabs}
                selectedTab={selectedTab ?? 'CONFLICT'}
                onSelect={handleTabSelect}
              />
            )}

            <Box display="grid" rowGap={2}>
              <ChangeList
                merge={merge}
                changes={changes}
                selectedTab={selectedTab ?? 'CONFLICT'}
                includedCount={currentTab?.count ?? 0}
                excludedCount={currentTab?.excluded ?? 0}
                isLoading={changesLoadable.isLoading}
                hasNextPage={changesLoadable.hasNextPage}
                isFetchingNextPage={changesLoadable.isFetchingNextPage}
                onLoadMore={changesLoadable.fetchNextPage}
                onResolve={handleResolve}
                onResolveAll={handleResolveAll}
                busy={isRefreshing || isSaving}
                onSetExcluded={(change, excluded) => {
                  userSelectedTab.current = true;
                  handleSetExcluded(change, excluded);
                }}
                onSetTypeExcluded={(type, excluded) => {
                  userSelectedTab.current = true;
                  handleSetTypeExcluded(type, excluded);
                }}
              />
              <Alert severity="info">
                <div>
                  <T keyName="branch_merge_tags_labels_screenshots_joined" />
                </div>
                <div>
                  {merge.isUpdate ? (
                    <T keyName="branch_update_excluded_stay_pending" />
                  ) : (
                    <T keyName="branch_merge_excluded_stay_pending" />
                  )}
                </div>
              </Alert>
              <Box
                ref={actionsRef}
                display="flex"
                justifyContent="space-between"
                alignItems="center"
              >
                {actionControls}
              </Box>
            </Box>
          </StyledDetail>
        )
      )}
      {!actionsInView && merge && (
        <Portal>
          <StyledFloatingActions
            style={{
              left: MENU_WIDTH / 2,
            }}
          >
            <StyledFloatingActionsInner
              display="flex"
              justifyContent="space-between"
              alignItems="center"
              maxWidth={1200}
              mx="auto"
              width="100%"
              px={2}
              py={1.5}
            >
              {actionControls}
            </StyledFloatingActionsInner>
          </StyledFloatingActions>
        </Portal>
      )}
      <BranchProgressModal
        open={applyMutation.isLoading}
        title={
          merge?.isUpdate ? (
            <T keyName="branch_update_applying_title" />
          ) : (
            <T keyName="branch_merge_applying_title" />
          )
        }
        message={
          merge?.isUpdate ? (
            <T keyName="branch_update_applying_message" />
          ) : (
            <T keyName="branch_merge_applying_message" />
          )
        }
      />
      <BranchProgressModal
        open={refreshPreviewMutation.isLoading}
        title={<T keyName="branch_merge_refreshing_title" />}
        message={<T keyName="branch_merge_refreshing_message" />}
      />
    </BaseProjectView>
  );
};
