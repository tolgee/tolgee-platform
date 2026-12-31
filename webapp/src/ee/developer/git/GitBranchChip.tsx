import { Box, Tooltip } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { MonospaceChip } from 'tg.component/common/chips/MonospaceChip';

type Props = {
  name: string;
};

export const GitBranchChip = ({ name }: Props) => {
  const { t } = useTranslate();

  return (
    <Tooltip
      title={
        <>
          {t('git_branch_tooltip')}
          <br />
          {name}
        </>
      }
    >
      <Box display="inline-flex" minWidth={0} maxWidth="100%">
        <MonospaceChip>{name}</MonospaceChip>
      </Box>
    </Tooltip>
  );
};
