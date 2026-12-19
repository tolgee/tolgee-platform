import { FunctionComponent, ReactNode } from 'react';
import { Box, styled } from '@mui/material';
import {
  Key01,
  MessageTextSquare02,
  Translate01,
} from '@untitled-ui/icons-react';
import { SuggestionsToDecide } from 'tg.component/CustomIcons';
import {
  NotificationItem,
  NotificationItemProps,
} from 'tg.component/layout/Notifications/NotificationItem';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { LanguageFlags } from 'tg.component/languages/LanguageFlags';
import {
  workCountLabel,
  workOnlyReasonLabel,
  workReasonLabel,
  workReasons,
} from 'tg.component/layout/Notifications/WorkNotificationLabels';

const WORK_ICONS: Record<string, ReactNode> = {
  NEW_KEYS: <Key01 />,
  TRANSLATIONS_TO_CHECK: <Translate01 />,
  SUGGESTIONS: <SuggestionsToDecide />,
  COMMENT_ADDED: <MessageTextSquare02 />,
};

const StyledCount = styled(Box)`
  color: ${({ theme }) => theme.palette.primary.main};
`;

const StyledCountLine = styled(Box)`
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  column-gap: ${({ theme }) => theme.spacing(1)};
`;

const StyledReasons = styled(Box)`
  display: flex;
  flex-wrap: wrap;
  column-gap: ${({ theme }) => theme.spacing(1)};
  font-size: ${({ theme }) => theme.typography.caption.fontSize};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

export const WorkNotificationItem: FunctionComponent<NotificationItemProps> = ({
  notification,
  ...props
}) => {
  const reasons = workReasons(notification);
  const closeMutation = useApiMutation({
    url: '/v2/notifications/{id}/close',
    method: 'put',
    fetchOptions: { disableAutoErrorHandle: true },
  });

  return (
    <NotificationItem
      notification={notification}
      destinationUrl={notification.link}
      icon={WORK_ICONS[notification.type]}
      onClick={() => closeMutation.mutate({ path: { id: notification.id } })}
      {...props}
    >
      <Box data-cy="notifications-work-item" data-cy-type={notification.type}>
        <StyledCountLine>
          <StyledCount
            data-cy="notifications-work-count"
            data-cy-count={notification.number}
          >
            {workCountLabel(notification.type, notification.number)}
          </StyledCount>
          {!!notification.languages?.length && (
            <LanguageFlags languages={notification.languages} />
          )}
        </StyledCountLine>
        {reasons.length > 0 && (
          <StyledReasons>
            {reasons.map((reason) => {
              const count = notification.reasonCounts![reason];
              return (
                <Box
                  key={reason}
                  data-cy="notifications-work-reason"
                  data-cy-reason={reason}
                  data-cy-count={count}
                >
                  {count === notification.number
                    ? workOnlyReasonLabel(reason)
                    : workReasonLabel(reason, count)}
                </Box>
              );
            })}
          </StyledReasons>
        )}
      </Box>
    </NotificationItem>
  );
};
