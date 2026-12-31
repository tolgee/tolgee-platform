import { Chip, styled } from '@mui/material';
import { MONOSPACE } from 'tg.constants/monospace';

const StyledChip = styled(Chip)`
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  font-family: ${MONOSPACE};
`;

type Props = {
  children?: React.ReactNode;
};

export const MonospaceChip = ({ children }: Props) => (
  <StyledChip variant="outlined" size="small" label={children} />
);
