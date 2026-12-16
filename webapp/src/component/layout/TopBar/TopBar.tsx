import { Link, useRouteMatch } from 'react-router-dom';
import { Box, styled, useTheme } from '@mui/material';
import AppBar from '@mui/material/AppBar';
import Toolbar from '@mui/material/Toolbar';
import Typography from '@mui/material/Typography';

import { useGlobalContext } from 'tg.globalContext/GlobalContext';
import {
  useConfig,
  useIsEmailVerified,
  useUser,
} from 'tg.globalContext/helpers';
import { TolgeeLogo } from 'tg.component/common/icons/TolgeeLogo';

import { UserMenu } from '../../security/UserMenu/UserMenu';
import { QuickStartTopBarButton } from '../QuickStartGuide/QuickStartTopBarButton';
import { LanguageMenu } from 'tg.component/layout/TopBar/LanguageMenu';
import { TopBarAnnouncements } from './announcements/TopBarAnnouncements';
import { TopBarTestClockInfo } from './TopBarTestClockInfo';
import { NotificationEmailOpenReporter } from 'tg.component/layout/Notifications/NotificationEmailOpenReporter';
import React, { FC } from 'react';
import { TrialChip } from 'tg.ee';
import { NotificationsTopBarButton } from 'tg.component/layout/Notifications/NotificationsTopBarButton';
import { LoginSignUpButtons } from 'tg.component/layout/TopBar/LoginSignUpButtons';
import { LINKS } from 'tg.constants/links';
import { useIsGuest } from 'tg.globalContext/helpers';

export const StyledAppBar = styled(AppBar)(
  ({ theme }) =>
    ({
      zIndex: theme.zIndex.drawer + 1,
      transition: 'transform 0.2s ease-in-out',
      ...theme.mixins.toolbar,
      background: theme.palette.navbar.background,
      color: theme.palette.text.primary,
      boxShadow:
        theme.palette.mode === 'light'
          ? `0px 4px 6px 0px rgba(0, 0, 0, 0.02);`
          : 'none',
    } as any)
);

const StyledToolbar = styled(Toolbar)`
  padding-right: 12.5px !important;
  padding-left: 12.5px !important;
`;

const StyledVersion = styled(Typography)`
  margin-left: ${({ theme }) => theme.spacing(2)};
  font-size: 11px;
`;

const StyledLogoTitle = styled(Typography)`
  font-size: 20px;
  font-weight: 500;
  font-family: Righteous, Rubik, Arial, sans-serif;
  transition: filter 0.2s ease-in-out;
`;

const StyledLogoWrapper = styled(Box)`
  transition: filter 0.2s ease-in-out;
`;

const StyledTolgeeLink = styled(Link)`
  text-decoration: inherit;
  outline: 0;

  &:focus .logoWrapper {
    filter: brightness(95%);
  }
`;

type Props = {
  hideQuickStart?: boolean;
  isAdminAccess?: boolean;
  isDebuggingCustomerAccount?: boolean;
  hideAppNavigation?: boolean;
};

export const TopBar: FC<React.PropsWithChildren<Props>> = ({
  hideQuickStart,
  hideAppNavigation,
  ...announcementProps
}) => {
  const config = useConfig();

  const topBarHidden = useGlobalContext((c) => !c.layout.topBarHeight);
  const topBannerSize = useGlobalContext((c) => c.layout.topBannerHeight);
  const quickStartEnabled = useGlobalContext((c) => c.quickStartGuide.enabled);

  const user = useUser();
  const isEmailVerified = useIsEmailVerified();
  const isGuest = useIsGuest();
  const onAuthPage = Boolean(
    useRouteMatch([LINKS.LOGIN.template, LINKS.SIGN_UP.template])
  );

  const theme = useTheme();
  const appNavigation = !hideAppNavigation;

  const logoContent = (
    <Box
      display="flex"
      alignItems="center"
      sx={{ color: theme.palette.navbar.text }}
    >
      <StyledLogoWrapper
        pr={1}
        display="flex"
        justifyItems="center"
        className="logoWrapper"
      >
        <TolgeeLogo
          fontSize="large"
          sx={{ color: theme.palette.navbar.logo }}
        />
      </StyledLogoWrapper>
      <StyledLogoTitle variant="h5" color="inherit">
        {config.appName}
      </StyledLogoTitle>
      <TrialChip />
      {config.showVersion && (
        <StyledVersion variant="body1">{config.version}</StyledVersion>
      )}
    </Box>
  );

  return (
    <StyledAppBar
      sx={{
        top: topBannerSize,
        transform:
          appNavigation && topBarHidden
            ? `translate(0px, -55px)`
            : `translate(0px, 0px)`,
      }}
    >
      <StyledToolbar>
        <Box flexGrow={1} display="flex">
          <Box data-cy="top-bar-logo">
            {appNavigation ? (
              <StyledTolgeeLink to={'/'} data-cy="top-bar-logo-link">
                {logoContent}
              </StyledTolgeeLink>
            ) : (
              logoContent
            )}
          </Box>
          {appNavigation && <TopBarAnnouncements {...announcementProps} />}
        </Box>
        {appNavigation && (
          <>
            {user && isEmailVerified && <NotificationsTopBarButton />}
            <TopBarTestClockInfo />
            <NotificationEmailOpenReporter />
            {quickStartEnabled && !hideQuickStart && <QuickStartTopBarButton />}
            {user && <UserMenu />}
          </>
        )}
        {(!user || !appNavigation) && <LanguageMenu />}
        {isGuest && !onAuthPage && <LoginSignUpButtons />}
      </StyledToolbar>
    </StyledAppBar>
  );
};
