import { TaskAssignedItem } from 'tg.component/layout/Notifications/TaskAssignedItem';
import { TaskFinishedItem } from 'tg.component/layout/Notifications/TaskFinishedItem';
import { TaskCanceledItem } from 'tg.component/layout/Notifications/TaskCanceledItem';
import { MfaEnabledItem } from 'tg.component/layout/Notifications/MfaEnabledItem';
import { MfaDisabledItem } from 'tg.component/layout/Notifications/MfaDisabledItem';
import { PasskeyAddedItem } from 'tg.component/layout/Notifications/PasskeyAddedItem';
import { PasswordChangedItem } from 'tg.component/layout/Notifications/PasswordChangedItem';
import { GitPushFailingItem } from 'tg.component/layout/Notifications/GitPushFailingItem';
import { GitUpdatesPausedItem } from 'tg.component/layout/Notifications/GitUpdatesPausedItem';
import { components } from 'tg.service/apiSchema.generated';
import { NotificationItemProps } from 'tg.component/layout/Notifications/NotificationItem';
import React from 'react';
import { WorkNotificationItem } from 'tg.component/layout/Notifications/WorkNotificationItem';
import { CommentNotificationItem } from 'tg.component/layout/Notifications/CommentNotificationItem';

type NotificationsComponentMap = Record<
  components['schemas']['NotificationModel']['type'],
  React.FC<React.PropsWithChildren<NotificationItemProps>>
>;

export const notificationComponents: NotificationsComponentMap = {
  TASK_ASSIGNED: TaskAssignedItem,
  TASK_FINISHED: TaskFinishedItem,
  TASK_CANCELED: TaskCanceledItem,
  MFA_ENABLED: MfaEnabledItem,
  MFA_DISABLED: MfaDisabledItem,
  PASSKEY_ADDED: PasskeyAddedItem,
  PASSWORD_CHANGED: PasswordChangedItem,
  NEW_KEYS: WorkNotificationItem,
  TRANSLATIONS_TO_CHECK: WorkNotificationItem,
  SUGGESTIONS: WorkNotificationItem,
  COMMENT_MENTION: CommentNotificationItem,
  COMMENT_REPLY: CommentNotificationItem,
  COMMENT_ADDED: WorkNotificationItem,
  GIT_PUSH_FAILING: GitPushFailingItem,
  GIT_UPDATES_PAUSED: GitUpdatesPausedItem,
};
