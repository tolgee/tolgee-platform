import { default as React, FunctionComponent } from 'react';
import { Box, styled, Tooltip } from '@mui/material';
import { AlertCircle, PauseCircle } from '@untitled-ui/icons-react';
import {
  NotificationItem,
  NotificationItemProps,
} from 'tg.component/layout/Notifications/NotificationItem';
import { LINKS, PARAMS } from 'tg.constants/links';
import { SystemActorAvatar } from 'tg.component/activity/SystemActor';
import { MonospaceChip } from 'tg.component/common/chips/MonospaceChip';

const StyledBranch = styled('div')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.75)};
  margin-top: ${({ theme }) => theme.spacing(0.5)};
  /* Without it the line, which does not wrap, widens its column and pushes the time out of the popup. */
  width: 0;
  min-width: 100%;
`;

const StyledRepository = styled('span')`
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
`;

const StyledChip = styled('span')`
  display: flex;
  flex-shrink: 0;
  min-width: 0;
  max-width: 60%;
`;

export const GitAlertItem: FunctionComponent<
  React.PropsWithChildren<NotificationItemProps>
> = ({ notification, children, ...props }) => {
  const isFailing = notification.type === 'GIT_PUSH_FAILING';
  const Icon = isFailing ? AlertCircle : PauseCircle;
  const { gitRepository, gitBranch } = notification;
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
      {gitRepository && (
        <Tooltip
          title={
            <>
              {gitRepository}
              <br />
              {gitBranch}
            </>
          }
        >
          <StyledBranch>
            <Box
              display="flex"
              flexShrink={0}
              color={isFailing ? 'error.main' : 'text.secondary'}
            >
              <Icon width={16} height={16} />
            </Box>
            <StyledRepository>{gitRepository}</StyledRepository>
            {gitBranch && (
              <StyledChip>
                <MonospaceChip>{gitBranch}</MonospaceChip>
              </StyledChip>
            )}
          </StyledBranch>
        </Tooltip>
      )}
    </NotificationItem>
  );
};
