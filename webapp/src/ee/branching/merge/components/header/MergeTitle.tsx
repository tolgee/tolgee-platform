import { T } from '@tolgee/react';
import { BranchNameChipNode } from 'tg.component/branching/BranchNameChip';
import React from 'react';
import { Box } from '@mui/material';
import { BranchMergeModel } from 'tg.ee.module/branching/merge/types';

export const MergeTitle = ({ merge }: { merge: BranchMergeModel }) => {
  const params = {
    branch: <BranchNameChipNode />,
    sourceName: merge.sourceBranchName,
    targetName: merge.targetBranchName,
  };
  return (
    <Box>
      {merge.isUpdate ? (
        <T keyName="branch_updating_from_title" params={params} />
      ) : (
        <T keyName="branch_merging_into_title" params={params} />
      )}
    </Box>
  );
};
