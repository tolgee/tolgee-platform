import { alpha, Box, Button, styled } from '@mui/material';

// Rows switch to the table layout on the list's own width (a container query, not the viewport);
// in the wide layout `display: contents` dissolves StyledRowMeta so its cells become row columns.
export const WIDE_LAYOUT = '760px';

// The action column is fixed: `auto` would be the button's width in rows but zero in the header.
export const SESSIONS_GRID_COLUMNS = '2.2fr 1.6fr 1.3fr 1.3fr 96px';
export const CONNECTED_APPS_GRID_COLUMNS = '1.6fr 1.8fr 1.4fr 1.2fr 1.2fr 96px';

export const StyledListContainer = styled(Box)`
  container-type: inline-size;

  & .listWrapper ul {
    padding: 0;
  }
`;

export const StyledHeaderRow = styled(Box)`
  display: none;

  @container (min-width: ${WIDE_LAYOUT}) {
    display: grid;
    gap: ${({ theme }) => theme.spacing(1)};
    padding: ${({ theme }) => theme.spacing(1, 1.5)};
    border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};
    font-size: ${({ theme }) => theme.typography.caption.fontSize};
    font-weight: ${({ theme }) => theme.typography.fontWeightMedium};
    line-height: ${({ theme }) => theme.typography.caption.lineHeight};
    color: ${({ theme }) => theme.palette.text.secondary};
  }
`;

export const StyledRow = styled(Box)`
  display: grid;
  gap: ${({ theme }) => theme.spacing(0.5, 1)};
  align-items: center;
  padding: ${({ theme }) => theme.spacing(1, 1.5)};
  border-bottom: 1px solid ${({ theme }) => theme.palette.divider1};
  grid-template-columns: 1fr auto;

  &:last-of-type {
    border-bottom: none;
  }
`;

export const StyledRowMeta = styled(Box)`
  grid-area: meta;
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: ${({ theme }) => theme.spacing(0.5, 2)};

  @container (min-width: ${WIDE_LAYOUT}) {
    display: contents;
  }
`;

export const StyledRowCell = styled(Box)`
  display: flex;
  align-items: baseline;
  gap: ${({ theme }) => theme.spacing(0.75)};
  min-width: 0;
  font-size: ${({ theme }) => theme.typography.body2.fontSize};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

export const StyledRowInlineLabel = styled('span')`
  flex-shrink: 0;
  font-size: ${({ theme }) => theme.typography.caption.fontSize};
  color: ${({ theme }) => theme.palette.text.disabled};

  @container (min-width: ${WIDE_LAYOUT}) {
    display: none;
  }
`;

export const StyledRowRevokeButton = styled(Button)`
  color: ${({ theme }) => theme.palette.text.secondary};

  &:hover {
    color: ${({ theme }) => theme.palette.error.main};
    background: ${({ theme }) =>
      alpha(theme.palette.error.main, theme.palette.action.hoverOpacity)};
  }
`;

export const StyledRowAction = styled(Box)`
  grid-area: action;
  justify-self: end;
`;
