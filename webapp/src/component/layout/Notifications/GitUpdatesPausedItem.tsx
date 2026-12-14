import { default as React, FunctionComponent } from 'react';
import { T } from '@tolgee/react';
import { NotificationItemProps } from 'tg.component/layout/Notifications/NotificationItem';
import { GitAlertItem } from 'tg.component/layout/Notifications/GitAlertItem';

export const GitUpdatesPausedItem: FunctionComponent<
  React.PropsWithChildren<NotificationItemProps>
> = (props) => {
  return (
    <GitAlertItem {...props}>
      <T
        keyName="notifications-git-updates-paused"
        defaultValue="Updates of a Git branch are paused"
      />
    </GitAlertItem>
  );
};
