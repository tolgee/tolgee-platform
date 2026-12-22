import React from 'react';
import { LINKS } from 'tg.constants/links';
import { BaseUserSettingsView } from 'tg.views/userSettings/BaseUserSettingsView';
import { T, useTranslate } from '@tolgee/react';
import { Box, Button, styled, Tooltip } from '@mui/material';
import { InfoCircle } from '@untitled-ui/icons-react';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { messageService } from 'tg.service/MessageService';
import {
  Channel,
  ChannelRow,
} from 'tg.views/userSettings/notifications/ChannelRow';
import { StyledSectionTitle } from 'tg.views/userSettings/notifications/notificationsTableStyles';
import { NotificationProjectsSection } from 'tg.views/userSettings/notifications/NotificationProjectsSection';
import { useResetNotificationSettings } from 'tg.views/userSettings/notifications/useResetNotificationSettings';
import { useNotificationSettings } from 'tg.views/userSettings/notifications/useNotificationSettings';
import { WorkEmailFrequencyRow } from 'tg.views/userSettings/notifications/WorkEmailFrequencyRow';
import { EmailSentLabel } from 'tg.views/userSettings/notifications/EmailSentLabel';
import { ChannelColumnHeaders } from 'tg.views/userSettings/notifications/ChannelColumnHeaders';
import {
  NotificationKind,
  useNotificationKinds,
} from 'tg.views/userSettings/notifications/useNotificationKinds';

const StyledRoot = styled(Box)`
  display: grid;
  grid-template-columns: 1fr 72px 72px;
  grid-auto-rows: auto;
  grid-row-gap: ${({ theme }) => theme.spacing(1.5)};
  padding-bottom: ${({ theme }) => theme.spacing(8)};
`;

const StyledSectionSpacer = styled(Box)`
  grid-column: 1 / -1;
  height: ${({ theme }) => theme.spacing(3)};
`;

export const NotificationsView: React.FC<
  React.PropsWithChildren<unknown>
> = () => {
  const { t } = useTranslate();
  const kinds = useNotificationKinds();

  const settingsLoadable = useNotificationSettings();
  const preferencesLoadable = useApiQuery({
    url: '/v2/user-preferences',
    method: 'get',
  });
  const projectsLoadable = useApiQuery({
    url: '/v2/notification-settings/projects',
    method: 'get',
    options: { keepPreviousData: true },
  });
  const settingMutation = useApiMutation({
    url: '/v2/notification-settings',
    method: 'put',
  });
  const settings = settingsLoadable.data;
  const projects = projectsLoadable.data;
  const confirmReset = useResetNotificationSettings();

  if (!settings || !projects) {
    return null;
  }

  const allowedGroups = new Set(projects.flatMap((p) => p.availableGroups));
  const workKinds = kinds.filter(
    (kind) => kind.emailedInSummary && allowedGroups.has(kind.group)
  );

  const change = async (
    kind: NotificationKind,
    channel: Channel,
    enabled: boolean
  ) => {
    await settingMutation.mutateAsync({
      content: {
        'application/json': { group: kind.group, channel, enabled },
      },
    });
    messageService.success(
      <T keyName="settings_notifications_message_saved" />
    );
    settingsLoadable.refetch();
  };

  const summaryOff = settings.summaryFrequency === 'OFF';

  const renderRow = (kind: NotificationKind) => (
    <ChannelRow
      key={kind.group}
      label={kind.label}
      description={kind.description}
      inApp={{ checked: settings[kind.settingsKey].inApp }}
      email={{
        checked: settings[kind.settingsKey].email,
        disabledReason:
          kind.emailedInSummary && summaryOff
            ? t(
                'settings_notifications_email_needs_frequency',
                'Choose how often the email is sent first'
              )
            : undefined,
      }}
      onChange={(channel, enabled) => change(kind, channel, enabled)}
      dataCyType={kind.group}
    />
  );

  return (
    <BaseUserSettingsView
      windowTitle={t('settings_notifications_title')}
      title={t('settings_notifications_title')}
      titleVariant="h4"
      loading={settingsLoadable.isFetching || projectsLoadable.isFetching}
      navigation={[
        [
          t('user_menu_notifications'),
          LINKS.USER_ACCOUNT_NOTIFICATIONS.build(),
        ],
      ]}
      hideChildrenOnLoading={false}
      customButtons={[
        <Button
          key="reset"
          color="inherit"
          sx={{
            color: 'text.primary',
            mr: -2,
            visibility: settings.customized ? 'visible' : 'hidden',
          }}
          onClick={confirmReset}
          data-cy="notifications-settings-reset"
        >
          {t('settings_notifications_reset', 'Reset to defaults')}
        </Button>,
      ]}
    >
      <StyledRoot>
        <EmailSentLabel>
          {t(
            'settings_notifications_email_sent_instantly',
            'Email sent instantly'
          )}
        </EmailSentLabel>
        <ChannelColumnHeaders />
        {kinds
          .filter((kind) => !kind.emailedInSummary)
          .filter(
            (kind) =>
              kind.group !== 'GIT_INTEGRATION' || allowedGroups.has(kind.group)
          )
          .map(renderRow)}
        <ChannelRow
          label={t('settings_notifications_account_security_description')}
          description={t(
            'settings_notifications_account_security_subdescription'
          )}
          inApp={{
            checked: settings.accountSecurity.inApp,
            disabledReason: t(
              'settings_notifications_tooltip_cannot_be_turned_off'
            ),
          }}
          email={{
            checked: settings.accountSecurity.email,
            disabledReason: t(
              'settings_notifications_tooltip_cannot_be_turned_off'
            ),
          }}
          onChange={() => {}}
          dataCyType="ACCOUNT_SECURITY"
        />

        {workKinds.length > 0 && (
          <>
            <StyledSectionSpacer />
            <StyledSectionTitle
              display="flex"
              alignItems="center"
              gap={0.5}
              gridColumn="1 / -1"
            >
              {t('settings_notifications_group_my_work', 'Work for you')}
              <Tooltip
                title={t(
                  'settings_notifications_my_work_languages_hint',
                  'Covers the languages you can translate. You can change them for each project below.'
                )}
                disableInteractive
              >
                <Box display="flex" color="text.secondary">
                  <InfoCircle width={16} height={16} />
                </Box>
              </Tooltip>
            </StyledSectionTitle>
            <WorkEmailFrequencyRow
              value={settings.summaryFrequency}
              timeZone={preferencesLoadable.data?.timeZone}
            />
            <ChannelColumnHeaders />
            {workKinds.map(renderRow)}
          </>
        )}

        {projects.length > 0 && (
          <>
            <StyledSectionSpacer />
            <StyledSectionTitle gridColumn="1 / -1" py={1}>
              {t('settings_notifications_group_projects', 'Projects')}
            </StyledSectionTitle>
            <NotificationProjectsSection projects={projects} />
          </>
        )}
      </StyledRoot>
    </BaseUserSettingsView>
  );
};
