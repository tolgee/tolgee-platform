import { FC, ReactElement, ReactNode } from 'react';
import { Badge, Tooltip } from '@mui/material';

type Props = {
  pending: boolean;
  active: boolean;
  tooltip: ReactNode;
  pendingTooltip: ReactNode;
  children: ReactElement;
};

export const BranchAction: FC<Props> = ({
  pending,
  active,
  tooltip,
  pendingTooltip,
  children,
}) => {
  if (pending) {
    return (
      <Tooltip title={pendingTooltip}>
        <Badge variant="dot" color="warning">
          {children}
        </Badge>
      </Tooltip>
    );
  }
  if (!active) {
    return null;
  }
  return <Tooltip title={tooltip}>{children}</Tooltip>;
};
