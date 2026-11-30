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
  return (
    <NotificationItem
      notification={notification}
      destinationUrl={LINKS.USER_ACCOUNT_SECURITY.build()}
      {...props}
    >
      <b>{notification.originatingUser?.name}</b>
      {'\u205F'}
      <T keyName="notifications-passkey-added" defaultValue="added a passkey" />
    </NotificationItem>
  );
};
