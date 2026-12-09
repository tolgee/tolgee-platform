import { Box, Link, MenuItem, Select, styled, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Link as RouterLink } from 'react-router-dom';

import { LINKS } from 'tg.constants/links';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { messageService } from 'tg.service/MessageService';
import { useNotificationSettings } from 'tg.views/userSettings/notifications/useNotificationSettings';

type Frequency =
  components['schemas']['NotificationSettingModel']['summaryFrequency'];

const StyledHint = styled(Typography)`
  color: ${({ theme }) => theme.palette.text.disabled};
  font-style: italic;
`;

type Props = {
  value: Frequency;
  timeZone: string | undefined;
};

export const WorkEmailFrequencyRow = ({ value, timeZone }: Props) => {
  const { t } = useTranslate();
  const settingsQuery = useNotificationSettings();
  const mutation = useApiMutation({
    url: '/v2/notification-settings/summary',
    method: 'put',
  });

  const change = async (frequency: Frequency) => {
    await mutation.mutateAsync({
      content: { 'application/json': { frequency } },
    });
    messageService.success(
      <T keyName="settings_notifications_message_saved" />
    );
    await settingsQuery.refetch();
  };

  const params = {
    timeZone: timeZone || 'UTC',
    link: <Link component={RouterLink} to={LINKS.USER_PROFILE.build()} />,
  };

  const hint = () => {
    switch (value) {
      case 'THREE_TIMES_A_DAY':
        return (
          <T
            keyName="settings_notifications_summary_hint_three_times"
            defaultValue="8:00, 12:00 and 16:00, {timeZone} · <link>Set timezone ↗</link>"
            params={params}
          />
        );
      case 'DAILY':
        return (
          <T
            keyName="settings_notifications_summary_hint_daily"
            defaultValue="Every day at 8:00, {timeZone} · <link>Set timezone ↗</link>"
            params={params}
          />
        );
      case 'WEEKLY':
        return (
          <T
            keyName="settings_notifications_summary_hint_weekly"
            defaultValue="Every Monday at 8:00, {timeZone} · <link>Set timezone ↗</link>"
            params={params}
          />
        );
      case 'OFF':
        return (
          <T
            keyName="settings_notifications_summary_hint_off"
            defaultValue="Work stays in the app only."
          />
        );
    }
  };

  return (
    <Box
      gridColumn="1 / -1"
      display="flex"
      flexWrap="wrap"
      alignItems="center"
      columnGap={6}
      rowGap={1}
    >
      <Box flex="1 1 300px">
        <Typography variant="body1">
          {t('settings_notifications_summary_frequency', 'Frequency')}
        </Typography>
        <StyledHint variant="body2" data-cy="notifications-summary-hint">
          {hint()}
        </StyledHint>
      </Box>
      <Select
        size="small"
        value={value}
        disabled={mutation.isLoading}
        data-cy="notifications-summary-frequency"
        sx={{ minWidth: (theme) => theme.spacing(25) }}
        onChange={(e) => change(e.target.value as Frequency)}
      >
        <MenuItem
          value="THREE_TIMES_A_DAY"
          data-cy="notifications-summary-frequency-option"
          data-cy-option="THREE_TIMES_A_DAY"
        >
          {t(
            'settings_notifications_summary_three_times_a_day',
            '3 times a day'
          )}
        </MenuItem>
        <MenuItem
          value="DAILY"
          data-cy="notifications-summary-frequency-option"
          data-cy-option="DAILY"
        >
          {t('settings_notifications_summary_daily', 'Every day')}
        </MenuItem>
        <MenuItem
          value="WEEKLY"
          data-cy="notifications-summary-frequency-option"
          data-cy-option="WEEKLY"
        >
          {t('settings_notifications_summary_weekly', 'Every Monday')}
        </MenuItem>
        <MenuItem
          value="OFF"
          data-cy="notifications-summary-frequency-option"
          data-cy-option="OFF"
        >
          {t('settings_notifications_summary_off', 'Off')}
        </MenuItem>
      </Select>
    </Box>
  );
};
