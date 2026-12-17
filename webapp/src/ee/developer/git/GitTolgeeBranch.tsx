import { Box, Tooltip, useTheme } from '@mui/material';
import { useTranslate } from '@tolgee/react';
import { ArrowRight } from '@untitled-ui/icons-react';

import { BranchNameChip } from 'tg.component/branching/BranchNameChip';

type Props = {
  name: string;
  size?: 'small' | 'default';
  /** Said in a tooltip, in place of what the chip is. */
  hint?: string;
};

/** The Tolgee branch whose translations go to the Git branch next to it. */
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

export const GitBranchArrow = () => {
  const theme = useTheme();

  return (
    <ArrowRight
      width={16}
      height={16}
      color={theme.palette.text.secondary}
      style={{ flexShrink: 0 }}
      aria-hidden
    />
  );
};
