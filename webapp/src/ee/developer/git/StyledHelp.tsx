import { styled } from '@mui/material';

export const StyledHelp = styled('div')`
  ${({ theme }) => theme.typography.caption};
  color: ${({ theme }) => theme.palette.text.secondary};
`;
