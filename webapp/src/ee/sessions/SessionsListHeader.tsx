import { Box, styled } from '@mui/material';
import { T } from '@tolgee/react';

import {
  SESSIONS_GRID_COLUMNS,
  StyledHeaderRow,
  WIDE_LAYOUT,
} from 'tg.ee.module/accountSecurity/accountListRow';

const StyledRoot = styled(StyledHeaderRow)`
  @container (min-width: ${WIDE_LAYOUT}) {
    grid-template-columns: ${SESSIONS_GRID_COLUMNS};
  }
`;

export function SessionsListHeader() {
  return (
    <StyledRoot data-cy="sessions-list-header">
      <Box>
        <T keyName="sessions-column-device" defaultValue="Device" />
      </Box>
      <Box>
        <T keyName="sessions-column-location" defaultValue="Location" />
      </Box>
      <Box>
        <T keyName="sessions-column-signed-in" defaultValue="Signed in" />
      </Box>
      <Box>
        <T keyName="sessions-column-last-used" defaultValue="Last used" />
      </Box>
      <Box />
    </StyledRoot>
  );
}
