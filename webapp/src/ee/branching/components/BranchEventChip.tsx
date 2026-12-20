import { FC, ReactNode } from 'react';
import { Tooltip, Typography } from '@mui/material';
import { DefaultChip } from 'tg.component/common/chips/DefaultChip';

type Props = {
  label: ReactNode;
  tooltip: ReactNode;
};

export const BranchEventChip: FC<Props> = ({ label, tooltip }) => (
  <Tooltip title={tooltip}>
    <DefaultChip
      tabIndex={0}
      label={<Typography variant="caption">{label}</Typography>}
    />
  </Tooltip>
);
