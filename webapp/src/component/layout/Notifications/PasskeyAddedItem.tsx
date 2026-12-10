import { default as React, FunctionComponent } from 'react';
import { T } from '@tolgee/react';
import {
  NotificationItem,
  NotificationItemProps,
} from 'tg.component/layout/Notifications/NotificationItem';
import { LINKS } from 'tg.constants/links';

type PasskeyAddedItemProps = NotificationItemProps;

export const PasskeyAddedItem: FunctionComponent<
  React.PropsWithChildren<PasskeyAddedItemProps>
> = ({ notification, ...props }) => {
  const user = notification.originatingUser;
  return (
    <NotificationItem
      notification={notification}
      destinationUrl={LINKS.USER_ACCOUNT_SECURITY.build()}
      {...props}
    >
      <T
        keyName="notifications-passkey-added"
        defaultValue="<b>{name}</b> added a passkey"
        params={{
          name: user?.name || user?.username || '',
          b: <b data-cy="notifications-passkey-added-user" />,
        }}
      />
    </NotificationItem>
  );
};
