import { FunctionComponent } from 'react';
import { Alert } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Redirect, useHistory } from 'react-router-dom';

import { StandardForm } from 'tg.component/common/form/StandardForm';
import { Validation } from 'tg.constants/GlobalValidationSchema';
import { useGlobalActions } from 'tg.globalContext/GlobalContext';
import { useConfig, useUser } from 'tg.globalContext/helpers';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { UserUpdateDTO } from 'tg.service/request.types';
import { UserProfileFields } from './UserProfileFields';
import { BaseUserSettingsView } from '../BaseUserSettingsView';
import { LINKS } from 'tg.constants/links';
import { messageService } from 'tg.service/MessageService';
import { tokenService } from 'tg.service/TokenService';

import { DeleteUserButton } from './DeleteUserButton';

type ProfileValues = UserUpdateDTO & { timeZone: string | null };

export const UserProfileView: FunctionComponent<
  React.PropsWithChildren<unknown>
> = () => {
  const { t } = useTranslate();
  const { refetchInitialData } = useGlobalActions();
  const managedBy = useApiQuery({
    url: `/v2/user/managed-by`,
    method: 'get',
  });
  const user = useUser();
  const preferences = useApiQuery({
    url: '/v2/user-preferences',
    method: 'get',
  });

  const setTimeZone = useApiMutation({
    url: '/v2/user-preferences/set-time-zone',
    method: 'put',
    invalidatePrefix: '/v2/user-preferences',
  });

  const updateUser = useApiMutation({
    url: '/v2/user',
    method: 'put',
  });

  const handleSubmit = async ({ timeZone, ...v }: ProfileValues) => {
    if (timeZone && timeZone !== preferences.data?.timeZone) {
      await setTimeZone.mutateAsync({
        content: { 'application/json': { timeZone, onlyIfEmpty: false } },
      });
    }
    if (!v.currentPassword) {
      delete v.currentPassword;
    }

    // @ts-ignore
    v.callbackUrl = window.location.protocol + '//' + window.location.host;
    updateUser.mutate(
      { content: { 'application/json': v } },
      {
        onSuccess() {
          messageService.success(
            <T keyName="User data - Successfully updated!" />
          );
          refetchInitialData();
        },
      }
    );
  };

  const history = useHistory();
  const config = useConfig();
  const isManaged = user?.accountType === 'MANAGED';
  // useSaveBrowserTimeZoneIfMissing is just saving this zone; a different initial value would reset the edited form
  const missingTimeZone = tokenService.isDebuggingCustomerAccount()
    ? null
    : Intl.DateTimeFormat().resolvedOptions().timeZone;

  if (!config.authentication) {
    return <Redirect to={LINKS.AFTER_LOGIN.build()} />;
  }

  return (
    <BaseUserSettingsView
      windowTitle={t('user_profile_title')}
      title={t('user_profile_title')}
      navigation={[[t('user_profile_title'), LINKS.USER_PROFILE.build()]]}
    >
      {isManaged && (
        <Alert severity="info" sx={{ mb: 4 }}>
          {managedBy.isLoading || !managedBy.data ? (
            <T keyName="managed-account-notice" />
          ) : (
            <T
              keyName="managed-account-notice-organization"
              params={{ organization: managedBy.data?.name }}
            />
          )}
        </Alert>
      )}
      {user && preferences.data && (
        <StandardForm
          saveActionLoadable={updateUser}
          customActions={<DeleteUserButton />}
          initialValues={
            {
              name: user.name,
              email: user.username,
              currentPassword: '',
              profileVisibility: user.profileVisibility,
              timeZone: preferences.data.timeZone ?? missingTimeZone,
            } as ProfileValues
          }
          validationSchema={Validation.USER_SETTINGS(
            user.accountType,
            user.username
          )}
          onCancel={() => history.goBack()}
          onSubmit={handleSubmit}
        >
          <UserProfileFields />
        </StandardForm>
      )}
    </BaseUserSettingsView>
  );
};
