import { ReactNode } from 'react';
import { Link, styled } from '@mui/material';

export const StyledHelp = styled('div')`
  ${({ theme }) => theme.typography.caption};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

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
