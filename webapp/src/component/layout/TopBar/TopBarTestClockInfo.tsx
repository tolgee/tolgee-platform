import { FC } from 'react';
import { useTestClock } from 'tg.service/useTestClock';
import { useDateFormatter } from 'tg.hooks/useLocale';
import { Box, Button, Tooltip } from '@mui/material';
import { T } from '@tolgee/react';
import { Link } from 'react-router-dom';
import { LINKS, PARAMS } from 'tg.constants/links';
import {
  useConfig,
  usePreferredOrganization,
  useUser,
} from 'tg.globalContext/helpers';
import { TestClockNotificationsMenu } from 'tg.component/layout/TopBar/TestClockNotificationsMenu';

export const TopBarTestClockInfo: FC<React.PropsWithChildren<unknown>> = () => {
  const testClock = useTestClock();

  const formatDate = useDateFormatter();

  const organization = usePreferredOrganization()?.preferredOrganization;
  const user = useUser();
  const config = useConfig();
  const testEndpointsOn =
    config.testClockEnabled || config.internalControllerEnabled;
  const showClock = Boolean(testClock && organization);

  if (!showClock && !(testEndpointsOn && user)) {
    return null;
  }

  return (
    <Box display="flex" alignItems="center">
      {showClock && (
        <Tooltip
          title={<T keyName="development-test-clock-topbar-info-tooltip" />}
        >
          <Button
            component={Link}
            to={LINKS.ORGANIZATION_BILLING_TEST_CLOCK_HELPER.build({
              [PARAMS.ORGANIZATION_SLUG]: organization!.slug,
            })}
            sx={(theme) => ({
              p: 0,
              mr: 1,
              mx: 0,
              display: 'flex',
              alignItems: 'center',
              flexDirection: 'column',
              boxShadow: `0px 0px 10px ${theme.palette.colors.red['100']}`,
            })}
          >
            <Box sx={{ fontSize: 14 }}>
              {formatDate(testClock!, { dateStyle: 'short' })}
            </Box>
            <Box sx={{ fontSize: 12, mt: '-10px' }}>
              {formatDate(testClock!, { timeStyle: 'short' })}
            </Box>
          </Button>
        </Tooltip>
      )}
      {user && testEndpointsOn && (
        <TestClockNotificationsMenu userId={user.id} />
      )}
    </Box>
  );
};
