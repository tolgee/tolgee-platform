import { FC } from 'react';
import { Box } from '@mui/material';
import { T } from '@tolgee/react';
import { Switch } from 'tg.component/common/Switch';
import {
  BranchMergeFilters,
  BranchMergeModel,
} from 'tg.ee.module/branching/merge/types';
import { showsExistingKeysOnlyFilter } from 'tg.ee.module/branching/merge/mergeFilterVisibility';

type Props = {
  merge: BranchMergeModel;
  onChange: (filters: BranchMergeFilters) => void;
  disabled: boolean;
};

export const MergeFilters: FC<Props> = ({ merge, onChange, disabled }) => (
  <Box display="flex" gap={3} flexWrap="wrap">
    <Switch
      data-cy="project-branch-merge-filter-reviewed-only"
      checked={merge.filters.reviewedOnly}
      disabled={disabled}
      onChange={(e) =>
        onChange({ ...merge.filters, reviewedOnly: e.target.checked })
      }
      label={<T keyName="branch_merge_filter_reviewed_only" />}
      helperText={
        <T
          keyName="branch_merge_filter_reviewed_only_hint"
          params={{ source: merge.sourceBranchName, b: <b /> }}
        />
      }
    />
    {showsExistingKeysOnlyFilter(merge.isUpdate) && (
      <Switch
        data-cy="project-branch-merge-filter-existing-keys-only"
        checked={merge.filters.existingKeysOnly}
        disabled={disabled}
        onChange={(e) =>
          onChange({ ...merge.filters, existingKeysOnly: e.target.checked })
        }
        label={<T keyName="branch_merge_filter_existing_keys_only" />}
        helperText={
          <T
            keyName="branch_merge_filter_existing_keys_only_hint"
            params={{ target: merge.targetBranchName, b: <b /> }}
          />
        }
      />
    )}
  </Box>
);
