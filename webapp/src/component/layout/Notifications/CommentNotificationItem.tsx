import { FunctionComponent } from 'react';
import { Box, styled } from '@mui/material';
import { T } from '@tolgee/react';
import { FlagImage } from '@tginternal/library/components/languages/FlagImage';
import { languageInfo } from '@tginternal/language-util/lib/generated/languageInfo';

import {
  NotificationItem,
  NotificationItemProps,
} from 'tg.component/layout/Notifications/NotificationItem';
import { CommentText } from 'tg.views/projects/translations/ToolsPanel/panels/Comments/CommentText';

const StyledKeyLine = styled(Box)`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(0.5)};
  min-width: 0;
`;

const StyledKey = styled('span')`
  color: ${({ theme }) => theme.palette.primary.main};
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
`;

const StyledPreview = styled(Box)`
  font-size: ${({ theme }) => theme.typography.caption.fontSize};
  color: ${({ theme }) => theme.palette.text.secondary};
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-top: ${({ theme }) => theme.spacing(0.25)};
`;

export const CommentNotificationItem: FunctionComponent<
  NotificationItemProps
> = ({ notification, ...props }) => {
  const comment = notification.linkedComment;
  const flag = comment && languageInfo[comment.languageTag]?.flags?.[0];
  const params = {
    name: notification.originatingUser?.name ?? '',
    b: <b />,
  };

  return (
    <NotificationItem
      notification={notification}
      destinationUrl={notification.link}
      {...props}
    >
      <Box data-cy="notifications-comment-item" minWidth={0}>
        <Box>
          {notification.type === 'COMMENT_MENTION' && (
            <T
              keyName="notifications-comment-mention"
              defaultValue="<b>{name}</b> mentioned you in a comment"
              params={params}
            />
          )}
          {notification.type === 'COMMENT_REPLY' && (
            <T
              keyName="notifications-comment-reply"
              defaultValue="<b>{name}</b> replied in a comment thread"
              params={params}
            />
          )}
          {notification.type === 'COMMENT_ADDED' && (
            <T
              keyName="notifications-comment-added"
              defaultValue="<b>{name}</b> added a comment"
              params={params}
            />
          )}
        </Box>
        {comment && (
          <>
            <StyledKeyLine data-cy="notifications-comment-key">
              <StyledKey>
                {comment.keyNamespace
                  ? `${comment.keyNamespace}:${comment.keyName}`
                  : comment.keyName}
              </StyledKey>
              {flag && (
                <FlagImage
                  flagEmoji={flag}
                  height={16}
                  style={{ flexShrink: 0 }}
                />
              )}
            </StyledKeyLine>
            <StyledPreview data-cy="notifications-comment-preview">
              <CommentText
                text={comment.text}
                mentionedUsers={comment.mentionedUsers}
              />
            </StyledPreview>
          </>
        )}
      </Box>
    </NotificationItem>
  );
};
