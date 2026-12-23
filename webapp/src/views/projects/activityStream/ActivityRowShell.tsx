import { MouseEvent, ReactNode, useId } from 'react';
import clsx from 'clsx';
import { Box, ButtonBase, styled, Tooltip } from '@mui/material';
import { ChevronDown, ChevronRight, ChevronUp } from '@untitled-ui/icons-react';
import { useDateFormatter } from 'tg.hooks/useLocale';

const StyledRow = styled('div')`
  grid-column: 1 / span 3;
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr) auto auto;
  align-items: start;
  column-gap: ${({ theme }) => theme.spacing(1.25)};
  margin: ${({ theme }) => theme.spacing(0, 0.5)};
  padding: ${({ theme }) => theme.spacing(1)};
  border-radius: ${({ theme }) => theme.spacing(1)};
  cursor: pointer;
  font-size: ${({ theme }) => theme.typography.body2.fontSize};
  line-height: 1.3;
  transition: background 0.1s ease-out;

  &.single {
    align-items: center;
  }

  &:hover {
    background: ${({ theme }) => theme.palette.cell.hover};
    transition: background 0.3s ease-in;
  }

  & .hover-only {
    opacity: 0;
    transition: opacity 0.15s;
  }

  &:hover .hover-only,
  &:focus-within .hover-only {
    opacity: 1;
  }

  &.expanded {
    background: ${({ theme }) => theme.palette.cell.selected};
  }

  b {
    font-weight: 600;
  }
`;

const StyledTitle = styled(Box)`
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: ${({ theme }) => theme.spacing(0.25, 0.5)};
  min-width: 0;
`;

const StyledTime = styled(Box)`
  align-self: center;
  font-size: ${({ theme }) => theme.typography.caption.fontSize};
  white-space: nowrap;
  color: ${({ theme }) => theme.palette.text.secondary};
`;

const StyledToggle = styled(ButtonBase)`
  align-self: center;
  margin-left: ${({ theme }) => theme.spacing(1)};
  border-radius: ${({ theme }) => theme.spacing(0.5)};
  color: ${({ theme }) => theme.palette.text.secondary};

  &:focus-visible {
    outline: 2px solid ${({ theme }) => theme.palette.primary.main};
    outline-offset: 2px;
  }
`;

type Props = {
  avatar: ReactNode;
  timestamp: number;
  children: ReactNode;
  onClick: () => void;
  singleLine?: boolean;
  'data-cy': string;
  'data-cy-type'?: string;
} & ({ expanded: boolean } | { opensDialog: true });

export const ActivityRowShell = ({
  avatar,
  timestamp,
  children,
  onClick,
  singleLine,
  'data-cy': dataCy,
  'data-cy-type': dataCyType,
  ...behavior
}: Props) => {
  const titleId = useId();
  const formatDate = useDateFormatter();
  const opensDialog = 'opensDialog' in behavior;
  const expanded = opensDialog ? undefined : behavior.expanded;
  const Chevron = opensDialog
    ? ChevronRight
    : expanded
    ? ChevronUp
    : ChevronDown;

  const handleClick = (e: MouseEvent<HTMLElement>) => {
    if (isInLink(e)) return;
    onClick();
  };

  return (
    <StyledRow
      onClick={handleClick}
      className={clsx({ expanded, single: singleLine })}
      data-cy={dataCy}
      data-cy-type={dataCyType}
    >
      <Box display="flex">{avatar}</Box>
      <StyledTitle id={titleId}>{children}</StyledTitle>
      <Tooltip
        title={formatDate(timestamp, {
          dateStyle: 'medium',
          timeStyle: 'short',
        })}
        placement="top"
        disableInteractive
      >
        <StyledTime>{formatDate(timestamp, { timeStyle: 'short' })}</StyledTime>
      </Tooltip>
      <StyledToggle
        aria-labelledby={titleId}
        aria-expanded={expanded}
        aria-haspopup={opensDialog ? 'dialog' : undefined}
        className={clsx({ 'hover-only': opensDialog })}
        data-cy="activity-row-toggle"
      >
        <Chevron width={18} height={18} />
      </StyledToggle>
    </StyledRow>
  );
};

const isInLink = (e: MouseEvent) =>
  Boolean((e.target as HTMLElement).closest('a'));
