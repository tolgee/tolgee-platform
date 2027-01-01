import { FC } from 'react';
import { Box } from '@mui/material';
import { T } from '@tolgee/react';

import { EmptyListMessage } from 'tg.component/common/EmptyListMessage';
import { BranchMergeModel } from 'tg.ee.module/branching/merge/types';

type Props = {
  merge: BranchMergeModel;
  hasFilters: boolean;
};

const EmptyMessage: FC<Props> = ({ merge, hasFilters }) => {
  if (hasFilters) {
    return <T keyName="branch_merge_no_changes_match_filters" />;
  }
  if (merge.isUpdate) {
    return (
      <T
        keyName="branch_up_to_date_message"
        params={{
          branch: merge.targetBranchName,
          origin: merge.sourceBranchName,
          b: <b />,
        }}
      />
    );
  }
  return (
    <T
      keyName="branch_merge_nothing_to_merge"
      params={{
        target: merge.targetBranchName,
        source: merge.sourceBranchName,
        b: <b />,
      }}
    />
  );
};

export const MergeEmptyState: FC<Props> = (props) => (
  <Box data-cy="project-branch-merge-empty">
    <EmptyListMessage>
      <EmptyMessage {...props} />
    </EmptyListMessage>
  </Box>
);
