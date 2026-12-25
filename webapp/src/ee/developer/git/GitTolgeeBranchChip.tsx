import { Box, Tooltip } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { BranchNameChip } from 'tg.component/branching/BranchNameChip';

type Props = {
  name: string;
  size?: 'small' | 'default';
  /** Said in a tooltip, in place of what the chip is. */
  hint?: string;
};

export const GitTolgeeBranchChip = ({ name, size = 'small', hint }: Props) => {
  const { t } = useTranslate();

  return (
    <Tooltip title={hint ?? t('git_tolgee_branch_tooltip')}>
      <Box
        display="inline-flex"
        minWidth={0}
        maxWidth="100%"
        data-cy="git-tolgee-branch"
        data-cy-name={name}
      >
        <BranchNameChip name={name} size={size} />
      </Box>
    </Tooltip>
  );
};
