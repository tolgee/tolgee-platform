import React from 'react';
import { Alert, Box, styled, Typography } from '@mui/material';
import { T } from '@tolgee/react';
import {
  BranchMergeFilters,
  BranchMergeModel,
} from 'tg.ee.module/branching/merge/types';
import { StatsBlock } from 'tg.ee.module/branching/merge/components/header/StatsBlock';
import { MergeTitle } from 'tg.ee.module/branching/merge/components/header/MergeTitle';
import { MergeFilters } from 'tg.ee.module/branching/merge/components/header/MergeFilters';

type Props = {
  merge: BranchMergeModel;
  onFiltersChange: (filters: BranchMergeFilters) => void;
  filtersBusy: boolean;
  willDeleteBranch: boolean;
  showStats?: boolean;
  showFilters?: boolean;
};

const StyledHead = styled(Box)`
  display: flex;
  justify-content: space-between;
  margin-bottom: ${({ theme }) => theme.spacing(2)};
  align-items: center;
`;

const StyledBody = styled(Box)`
  display: flex;
  flex-direction: column;
  gap: ${({ theme }) => theme.spacing(2)};
`;

export const MergeHeader: React.FC<React.PropsWithChildren<Props>> = ({
  merge,
  onFiltersChange,
  filtersBusy,
  willDeleteBranch,
  showStats = true,
  showFilters = true,
}) => {
  const hasUnresolvedConflicts = merge.keyUnresolvedConflictsCount > 0;

  return (
    <>
      <StyledHead>
        <Typography variant="h4">
          {merge.isUpdate ? (
            <T keyName="branches_update_title" />
          ) : (
            <T keyName="branches_merge_title" />
          )}
        </Typography>
      </StyledHead>

      <StyledBody
        data-cy="project-branch-merge-detail"
        data-cy-direction={merge.isUpdate ? 'update' : 'merge'}
      >
        <MergeTitle merge={merge} />

        {hasUnresolvedConflicts && (
          <Alert severity="warning">
            {merge.isUpdate ? (
              <T
                keyName="branch_update_unresolved_conflicts_alert"
                params={{ value: merge.keyUnresolvedConflictsCount, b: <b /> }}
              />
            ) : (
              <T
                keyName="branch_merges_unresolved_conflicts_alert"
                params={{ value: merge.keyUnresolvedConflictsCount, b: <b /> }}
              />
            )}
          </Alert>
        )}

        {willDeleteBranch && merge.uncompletedTasksCount > 0 && (
          <Alert severity="warning">
            <T
              keyName="branch_merges_uncompleted_tasks_alert"
              params={{ value: merge.uncompletedTasksCount, b: <b /> }}
            />
          </Alert>
        )}

        {showStats && <StatsBlock merge={merge} />}

        {showFilters && (
          <MergeFilters
            merge={merge}
            onChange={onFiltersChange}
            disabled={Boolean(merge.mergedAt) || filtersBusy}
          />
        )}
      </StyledBody>
    </>
  );
};
