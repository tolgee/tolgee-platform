import { ReactNode } from 'react';
import { Link } from '@mui/material';

export const GitHubLink = ({
  onClick,
  children,
}: {
  onClick: () => void;
  children?: ReactNode;
}) => (
  <Link
    component="button"
    type="button"
    onClick={onClick}
    sx={{ verticalAlign: 'baseline' }}
  >
    {children}
  </Link>
);
