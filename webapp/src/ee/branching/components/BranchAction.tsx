import { FC, ReactElement, ReactNode } from 'react';
import { Badge, Tooltip } from '@mui/material';

type Props = {
  pending: boolean;
  tooltip: ReactNode;
  pendingTooltip: ReactNode;
  children: ReactElement;
};

export const BranchAction: FC<Props> = ({
  pending,
  tooltip,
  pendingTooltip,
  children,
}) => {
  if (pending) {
    return (
      <Badge variant="dot" color="warning" data-cy="branch-action-pending">
        <Tooltip title={pendingTooltip}>{children}</Tooltip>
      </Badge>
    );
  }
  return <Tooltip title={tooltip}>{children}</Tooltip>;
};
