import { default as React, FunctionComponent } from 'react';
import { T } from '@tolgee/react';
import {
  NotificationItem,
  NotificationItemProps,
} from 'tg.component/layout/Notifications/NotificationItem';
import { LINKS, PARAMS } from 'tg.constants/links';

export const GitPushFailingItem: FunctionComponent<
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
        keyName="notifications-git-push-failing"
        defaultValue="Translations could not be pushed to Git"
      />
    </NotificationItem>
  );
};
