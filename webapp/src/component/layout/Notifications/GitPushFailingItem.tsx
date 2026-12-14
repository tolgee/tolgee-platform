import { default as React, FunctionComponent } from 'react';
import { T } from '@tolgee/react';
import { NotificationItemProps } from 'tg.component/layout/Notifications/NotificationItem';
import { GitAlertItem } from 'tg.component/layout/Notifications/GitAlertItem';

export const GitPushFailingItem: FunctionComponent<
  React.PropsWithChildren<NotificationItemProps>
> = (props) => {
  return (
    <GitAlertItem {...props}>
      <T
        keyName="notifications-git-push-failing"
        defaultValue="Translations could not be pushed to Git"
      />
    </GitAlertItem>
  );
};
