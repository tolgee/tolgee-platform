import { Box, styled } from '@mui/material';
import { T } from '@tolgee/react';

import {
  CONNECTED_APPS_GRID_COLUMNS,
  StyledHeaderRow,
  WIDE_LAYOUT,
} from 'tg.ee.module/accountSecurity/accountListRow';

const StyledRoot = styled(StyledHeaderRow)`
  @container (min-width: ${WIDE_LAYOUT}) {
    grid-template-columns: ${CONNECTED_APPS_GRID_COLUMNS};
  }
`;

export function ConnectedAppsListHeader() {
  return (
    <StyledRoot data-cy="connected-apps-list-header">
      <Box>
        <T keyName="connected-apps-column-app" />
      </Box>
      <Box>
        <T keyName="connected-apps-column-access" />
      </Box>
      <Box>
        <T keyName="connected-apps-column-projects" />
      </Box>
      <Box>
        <T keyName="connected-apps-column-authorized" />
      </Box>
      <Box>
        <T keyName="connected-apps-column-last-active" />
      </Box>
      <Box />
    </StyledRoot>
  );
}
