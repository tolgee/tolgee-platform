import { default as React, FunctionComponent } from 'react';
import { T } from '@tolgee/react';
import {
  NotificationItem,
  NotificationItemProps,
} from 'tg.component/layout/Notifications/NotificationItem';
import { LINKS, PARAMS } from 'tg.constants/links';

export const GitUpdatesPausedItem: FunctionComponent<
  React.PropsWithChildren<NotificationItemProps>
> = ({ notification, ...props }) => {
  return (
    <NotificationItem
      notification={notification}
      destinationUrl={LINKS.PROJECT_GIT.build({
        [PARAMS.PROJECT_ID]: notification.project?.id ?? 0,
      })}
      {...props}
    >
      <T
        keyName="notifications-git-updates-paused"
        defaultValue="Updates of a Git branch are paused"
      />
    </NotificationItem>
  );
};
