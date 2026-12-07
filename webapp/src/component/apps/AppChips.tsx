import React from 'react';
import { Chip, styled, Tooltip, Typography } from '@mui/material';

const StyledRow = styled('div')`
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.75)};
  min-width: 0;
`;

const StyledStack = styled('div')`
  display: grid;
  justify-items: start;
  gap: ${({ theme }) => theme.spacing(0.75)};
  min-width: 0;
`;

const StyledChips = styled('div')`
  display: flex;
  flex-wrap: wrap;
  gap: ${({ theme }) => theme.spacing(0.75)};
  min-width: 0;
`;

const StyledLabel = styled('span')(({ theme }) => ({
  ...theme.typography.caption,
  color: theme.palette.text.secondary,
}));

const StyledLabelWithHint = styled(StyledLabel)({
  textDecoration: 'underline dotted',
  textUnderlineOffset: 3,
  cursor: 'help',
});

const StyledChipLabel = styled('span')`
  display: inline-flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.5)};
`;

export type AppChipItem = {
  id: string;
  label: React.ReactNode;
};

type AppChipsProps = {
  items: (string | AppChipItem)[];
  dataCy: string;
  color?: 'default' | 'info' | 'warning';
  variant?: 'filled' | 'outlined';
  label?: React.ReactNode;
  tooltip?: React.ReactNode;
  emptyLabel?: React.ReactNode;
  stacked?: boolean;
};

const normalize = (item: string | AppChipItem): AppChipItem =>
  typeof item === 'string' ? { id: item, label: item } : item;

export const AppChips = ({
  items,
  dataCy,
  color,
  variant,
  label,
  tooltip,
  emptyLabel,
  stacked,
}: AppChipsProps) => {
  if (items.length === 0 && !emptyLabel) {
    return null;
  }

  const Wrapper = stacked ? StyledStack : StyledRow;

  const caption =
    label &&
    (tooltip ? (
      <Tooltip title={tooltip}>
        <StyledLabelWithHint>{label}</StyledLabelWithHint>
      </Tooltip>
    ) : (
      <StyledLabel>{label}</StyledLabel>
    ));

  if (items.length === 0) {
    return (
      <Wrapper>
        {caption}
        <Typography variant="caption" color="text.secondary" data-cy={dataCy}>
          {emptyLabel}
        </Typography>
      </Wrapper>
    );
  }

  return (
    <Wrapper>
      {caption}
      <StyledChips data-cy={dataCy}>
        {items.map(normalize).map((item) => (
          <Chip
            key={item.id}
            size="small"
            color={color}
            variant={variant}
            data-cy="app-chips-item"
            data-cy-id={item.id}
            label={<StyledChipLabel>{item.label}</StyledChipLabel>}
          />
        ))}
      </StyledChips>
    </Wrapper>
  );
};
