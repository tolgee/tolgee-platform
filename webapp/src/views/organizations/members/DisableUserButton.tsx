import { PauseCircle } from '@untitled-ui/icons-react';
import { T, useTranslate } from '@tolgee/react';

import { UserAvailabilityButton } from 'tg.views/organizations/members/UserAvailabilityButton';

export const DisableUserButton = (props: {
  userId: number;
  userName: string;
}) => {
  const { t } = useTranslate();
  return (
    <UserAvailabilityButton
      userId={props.userId}
      dataCy="organization-members-disable-user-button"
      url="/v2/organizations/{organizationId}/users/{userId}/disable"
      icon={<PauseCircle />}
      tooltip={t('organization_users_disable_user')}
      confirmMessage={
        <T
          keyName="really_disable_user_confirmation"
          params={{ userName: props.userName }}
        />
      }
      successMessage={<T keyName="organization_user_disabled_message" />}
    />
  );
};
