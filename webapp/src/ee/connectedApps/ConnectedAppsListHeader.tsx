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
        <T keyName="connected-apps-column-app" defaultValue="App" />
      </Box>
      <Box>
        <T keyName="connected-apps-column-access" defaultValue="Access" />
      </Box>
      <Box>
        <T keyName="connected-apps-column-projects" defaultValue="Projects" />
      </Box>
      <Box>
        <T
          keyName="connected-apps-column-authorized"
          defaultValue="Authorized"
        />
      </Box>
      <Box>
        <T
          keyName="connected-apps-column-last-active"
          defaultValue="Last active"
        />
      </Box>
      <Box />
    </StyledRoot>
  );
}
