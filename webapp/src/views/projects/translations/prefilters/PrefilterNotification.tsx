import { Box, styled } from '@mui/material';
import { T } from '@tolgee/react';
import { Bell01 } from '@untitled-ui/icons-react';

import { useApiQuery } from 'tg.service/http/useQueryApi';
import {
  workCountLabel,
  workReasonLabel,
  workReasons,
} from 'tg.component/layout/Notifications/WorkNotificationLabels';
import { PrefilterContainer } from 'tg.views/projects/translations/prefilters/ContainerPrefilter';

const StyledContent = styled(Box)`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(1)};
  overflow: hidden;
  white-space: nowrap;
`;

const StyledSecondary = styled(Box)`
  color: ${({ theme }) => theme.palette.text.secondary};
  overflow: hidden;
  text-overflow: ellipsis;
`;

type Props = {
  notificationId: number;
};

export const PrefilterNotification = ({ notificationId }: Props) => {
  const notificationLoadable = useApiQuery({
    url: '/v2/notification/{id}',
    method: 'get',
    path: { id: notificationId },
    options: {
      retry: false,
    },
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  const notification = notificationLoadable.data;

  if (notificationLoadable.isError) {
    return (
      <PrefilterContainer
        icon={<Bell01 width={20} height={20} />}
        title={
          <span data-cy="translations-notification-prefilter-unavailable">
            <T
              keyName="notification_filter_indicator_not_available"
              defaultValue="This notification is not available to you"
            />
          </span>
        }
        content={
          <StyledSecondary>
            <T
              keyName="notification_filter_indicator_not_available_hint"
              defaultValue="It was sent to someone else or it no longer exists. Clear the filter to see all strings."
            />
          </StyledSecondary>
        }
      />
    );
  }

  return (
    <PrefilterContainer
      icon={<Bell01 width={20} height={20} />}
      title={
        <span data-cy="translations-notification-prefilter">
          <T
            keyName="notification_filter_indicator_title"
            defaultValue="Notification"
          />
        </span>
      }
      content={
        notification && (
          <StyledContent>
            {workCountLabel(notification.type, notification.number)}
            {workReasons(notification).map((reason) => (
              <StyledSecondary key={reason}>
                {workReasonLabel(reason, notification.reasonCounts![reason])}
              </StyledSecondary>
            ))}
          </StyledContent>
        )
      }
    />
  );
};
