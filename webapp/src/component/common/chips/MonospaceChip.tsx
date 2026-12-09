import { Chip, styled } from '@mui/material';

const StyledChip = styled(Chip)`
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  font-family: ui-monospace, SFMono-Regular, SF Mono, Menlo, Consolas,
    Liberation Mono, monospace;
`;

type Props = {
  children?: React.ReactNode;
};

export const MonospaceChip = ({ children }: Props) => (
  <StyledChip variant="outlined" size="small" label={children} />
);
