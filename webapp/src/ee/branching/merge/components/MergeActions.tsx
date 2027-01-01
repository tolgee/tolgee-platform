import { FC } from 'react';
import {
  Box,
  Button,
  Checkbox,
  FormControlLabel,
  Portal,
  styled,
  Typography,
} from '@mui/material';
import { T } from '@tolgee/react';
import { useInView } from 'react-intersection-observer';

import { MENU_WIDTH } from 'tg.views/projects/projectMenu/SideMenu';
import { BranchMergeModel } from 'tg.ee.module/branching/merge/types';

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

type Props = {
  merge: BranchMergeModel;
  isNothingToMerge: boolean;
  canDeleteBranch: boolean;
  deleteBranchAfterMerge: boolean;
  onDeleteBranchAfterMergeChange: (value: boolean) => void;
  includedChanges: number;
  allChanges: number;
  readyToMerge: boolean;
  onApply: () => void;
  onBack: () => void;
};

export const MergeActions: FC<Props> = ({
  merge,
  isNothingToMerge,
  canDeleteBranch,
  deleteBranchAfterMerge,
  onDeleteBranchAfterMergeChange,
  includedChanges,
  allChanges,
  readyToMerge,
  onApply,
  onBack,
}) => {
  const { ref, inView } = useInView({ rootMargin: '0px', threshold: 0.1 });

  const backControls = (
    <Box display="flex" ml="auto">
      <Button
        variant="outlined"
        color="primary"
        data-cy="project-branch-merge-back"
        onClick={onBack}
      >
        <T keyName="branch_merge_back_button" />
      </Button>
    </Box>
  );

  const mergeControls = (
    <>
      {canDeleteBranch && (
        <FormControlLabel
          control={
            <Checkbox
              size="small"
              checked={deleteBranchAfterMerge}
              onChange={(event) =>
                onDeleteBranchAfterMergeChange(event.target.checked)
              }
              data-cy="project-branch-merge-delete-branch-checkbox"
            />
          }
          label={
            <T
              keyName="branch_merge_delete_branch_after_merge"
              params={{ b: <b />, branch: merge.sourceBranchName }}
            />
          }
        />
      )}
      <Box display="flex" columnGap={2} alignItems="center" ml="auto">
        <Typography
          color="textSecondary"
          data-cy="project-branch-merge-included-count"
          data-cy-included={includedChanges}
          data-cy-total={allChanges}
        >
          <T
            keyName="branch_merge_included_count"
            params={{ included: includedChanges, total: allChanges }}
          />
        </Typography>
        <Button
          variant="outlined"
          color="primary"
          data-cy="project-branch-merge-cancel"
          onClick={onBack}
        >
          <T keyName="branch_merge_cancel_button" />
        </Button>
        <Button
          variant="contained"
          color="primary"
          data-cy="project-branch-merge-apply"
          onClick={onApply}
          disabled={!readyToMerge}
        >
          {merge.isUpdate ? (
            <T keyName="branch_update_apply_button" />
          ) : (
            <T keyName="branch_merges_apply_button" />
          )}
        </Button>
      </Box>
    </>
  );

  const controls = isNothingToMerge ? backControls : mergeControls;

  return (
    <>
      <Box
        ref={ref}
        display="flex"
        justifyContent="space-between"
        alignItems="center"
      >
        {controls}
      </Box>
      {!inView && !isNothingToMerge && (
        <Portal>
          <StyledFloatingActions style={{ left: MENU_WIDTH / 2 }}>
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
              {controls}
            </StyledFloatingActionsInner>
          </StyledFloatingActions>
        </Portal>
      )}
    </>
  );
};
