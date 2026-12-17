import { Paper, styled } from '@mui/material';

export const AssistantCard = styled(Paper)`
  border: 1px solid ${({ theme }) => theme.palette.divider};
  border-radius: 12px;
  box-shadow: none;
  background: ${({ theme }) => theme.palette.background.paper};
`;
