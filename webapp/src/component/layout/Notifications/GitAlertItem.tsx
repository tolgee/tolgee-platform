import { default as React, FunctionComponent } from 'react';
import { Box, styled } from '@mui/material';
import { AlertCircle, PauseCircle } from '@untitled-ui/icons-react';
import {
  NotificationItem,
  NotificationItemProps,
} from 'tg.component/layout/Notifications/NotificationItem';
import { LINKS, PARAMS } from 'tg.constants/links';
import { SystemActorAvatar } from 'tg.component/activity/SystemActor';

const StyledBranch = styled('div')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.75)};
`;

const StyledGitBranch = styled('span')`
  color: ${({ theme }) => theme.palette.text.secondary};
`;

export const GitAlertItem: FunctionComponent<
  React.PropsWithChildren<NotificationItemProps>
> = ({ notification, children, ...props }) => {
  const isFailing = notification.type === 'GIT_PUSH_FAILING';
  const Icon = isFailing ? AlertCircle : PauseCircle;
  return (
    <NotificationItem
      notification={notification}
      destinationUrl={LINKS.PROJECT_GIT.build({
        [PARAMS.PROJECT_ID]: notification.project?.id ?? 0,
      })}
      icon={<SystemActorAvatar systemActor="GIT_INTEGRATION" />}
      {...props}
    >
      <Box>{children}</Box>
      {notification.gitRepository && (
        <StyledBranch>
          <Box
            display="flex"
            flexShrink={0}
            color={isFailing ? 'error.main' : 'text.secondary'}
          >
            <Icon width={16} height={16} />
          </Box>
          <span>{notification.gitRepository}</span>
          <StyledGitBranch>{notification.gitBranch}</StyledGitBranch>
        </StyledBranch>
      )}
    </NotificationItem>
  );
};
