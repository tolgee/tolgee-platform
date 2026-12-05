import { default as React, FunctionComponent } from 'react';
import { Box, Button, styled } from '@mui/material';
import { T } from '@tolgee/react';
import {
  NotificationItem,
  NotificationItemProps,
} from 'tg.component/layout/Notifications/NotificationItem';
import { LINKS } from 'tg.constants/links';

const StyledContent = styled(Box)`
  display: grid;
  justify-items: start;
  gap: ${({ theme }) => theme.spacing(1)};
`;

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
      <StyledContent>
        <span>
          <T
            keyName="notifications-passkey-added"
            defaultValue="<b>{name}</b> added a passkey"
            params={{
              name: user?.name || user?.username || '',
              b: <b data-cy="notifications-passkey-added-user" />,
            }}
          />
        </span>
        <Button
          component="span"
          size="small"
          variant="outlined"
          color="primary"
          tabIndex={-1}
          data-cy="notifications-passkey-added-review"
        >
          <T
            keyName="notifications-passkey-added-review"
            defaultValue="Review"
          />
        </Button>
      </StyledContent>
    </NotificationItem>
  );
};
