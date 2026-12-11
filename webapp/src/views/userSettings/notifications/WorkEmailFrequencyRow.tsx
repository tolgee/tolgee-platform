import { Box, Link, MenuItem, Select, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { useId } from 'react';
import { useQueryClient } from 'react-query';
import { Link as RouterLink } from 'react-router-dom';

import { LINKS } from 'tg.constants/links';
import { components } from 'tg.service/apiSchema.generated';
import { matchUrlPrefix, useApiMutation } from 'tg.service/http/useQueryApi';
import { messageService } from 'tg.service/MessageService';
import { NOTIFICATION_SETTINGS_PREFIX } from 'tg.views/userSettings/notifications/useNotificationSettings';
import { EmailSentLabel } from 'tg.views/userSettings/notifications/EmailSentLabel';

export type Frequency =
  components['schemas']['NotificationSettingModel']['summaryFrequency'];

export const FREQUENCIES: Frequency[] = [
  'HOURLY',
  'THREE_TIMES_A_DAY',
  'DAILY',
  'WEEKLY',
  'OFF',
];

export const useFrequencyLabels = (): Record<Frequency, string> => {
  const { t } = useTranslate();
  return {
    HOURLY: t('settings_notifications_summary_hourly', 'Every hour'),
    THREE_TIMES_A_DAY: t(
      'settings_notifications_summary_three_times_a_day',
      '3 times a day'
    ),
    DAILY: t('settings_notifications_summary_daily', 'Every day'),
    WEEKLY: t('settings_notifications_summary_weekly', 'Every Monday'),
    OFF: t('settings_notifications_summary_never', 'Never'),
  };
};

/** en-US names American zones (EST), en-GB European ones (CET); other zones get a GMT offset. */
const shortZoneName = (timeZone: string) => {
  try {
    return intlZoneName(timeZone);
  } catch {
    // the server also accepts zones that Intl rejects, like GMT+02:00
    return timeZone;
  }
};

const intlZoneName = (timeZone: string) => {
  const names = ['en-US', 'en-GB'].map(
    (locale) =>
      new Intl.DateTimeFormat(locale, { timeZone, timeZoneName: 'short' })
        .formatToParts(new Date())
        .find((part) => part.type === 'timeZoneName')?.value ?? timeZone
  );
  return names.find((name) => !name.startsWith('GMT')) ?? names[0];
};

type Props = {
  value: Frequency;
  timeZone: string | undefined;
};

export const WorkEmailFrequencyRow = ({ value, timeZone }: Props) => {
  const { t } = useTranslate();
  const queryClient = useQueryClient();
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
    await queryClient.invalidateQueries(
      matchUrlPrefix(NOTIFICATION_SETTINGS_PREFIX)
    );
  };

  const params = {
    timeZone: shortZoneName(timeZone || 'UTC'),
    link: <Link component={RouterLink} to={LINKS.USER_PROFILE.build()} />,
  };

  const hint = () => {
    switch (value) {
      case 'THREE_TIMES_A_DAY':
        return (
          <T
            keyName="settings_notifications_summary_at_three_times"
            defaultValue="at 8:00, 12:00, 16:00 ({timeZone}) · <link>Set timezone ↗</link>"
            params={params}
          />
        );
      case 'DAILY':
      case 'WEEKLY':
        return (
          <T
            keyName="settings_notifications_summary_at_eight"
            defaultValue="at 8:00 ({timeZone}) · <link>Set timezone ↗</link>"
            params={params}
          />
        );
    }
    return null;
  };

  const labels = useFrequencyLabels();
  const labelId = useId();

  return (
    <EmailSentLabel>
      <Box display="flex" alignItems="center" flexWrap="wrap" gap={1}>
        <span id={labelId}>
          {t('settings_notifications_email_sent', 'Email sent')}
        </span>
        <Select
          labelId={labelId}
          size="small"
          value={value}
          disabled={mutation.isLoading}
          data-cy="notifications-summary-frequency"
          sx={{ '& .MuiSelect-select': { py: 0.25, fontSize: 14 } }}
          onChange={(e) => change(e.target.value as Frequency)}
        >
          {FREQUENCIES.map((frequency) => (
            <MenuItem
              key={frequency}
              value={frequency}
              data-cy="notifications-summary-frequency-option"
              data-cy-option={frequency}
            >
              {labels[frequency]}
            </MenuItem>
          ))}
        </Select>
        <Typography
          variant="body2"
          color="text.secondary"
          data-cy="notifications-summary-hint"
        >
          {hint()}
        </Typography>
      </Box>
    </EmailSentLabel>
  );
};
