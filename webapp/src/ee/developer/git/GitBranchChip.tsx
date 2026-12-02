import { Chip, styled, Tooltip } from '@mui/material';
import { useTranslate } from '@tolgee/react';

const StyledChip = styled(Chip)`
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  font-family: ui-monospace, SFMono-Regular, SF Mono, Menlo, Consolas,
    Liberation Mono, monospace;
`;

type Props = {
  name: string;
};

export const GitBranchChip = ({ name }: Props) => {
  const { t } = useTranslate();

  return (
    <Tooltip title={t('git_branch_tooltip', 'Git branch')}>
      <StyledChip variant="outlined" size="small" label={name} />
    </Tooltip>
  );
};
