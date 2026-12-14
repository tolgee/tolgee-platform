import { ReactNode, useId } from 'react';
import { Box, Switch, Tooltip, Typography } from '@mui/material';
import { useTranslate } from '@tolgee/react';

export type Channel = 'IN_APP' | 'EMAIL';

export type ChannelState = { checked: boolean; disabledReason?: string };

type Props = {
  label: ReactNode;
  description?: ReactNode;
  inApp?: ChannelState;
  email: ChannelState;
  onChange: (channel: Channel, enabled: boolean) => void;
  dataCyType: string;
};

export const ChannelRow = ({
  label,
  description,
  inApp,
  email,
  onChange,
  dataCyType,
}: Props) => {
  const { t } = useTranslate();
  const id = useId();
  const channelNames: Record<Channel, string> = {
    IN_APP: t('settings_notifications_channel_in_app'),
    EMAIL: t('settings_notifications_channel_email'),
  };

  const cell = (channel: Channel, state: ChannelState) => (
    <Box display="flex" justifyContent="flex-end" alignItems="center">
      <span id={`${id}-${channel}`} hidden>
        {channelNames[channel]}
      </span>
      <Tooltip title={state.disabledReason ?? ''} disableInteractive>
        <span>
          <Switch
            sx={{ mr: -1.5 }}
            checked={state.checked}
            disabled={Boolean(state.disabledReason)}
            onChange={(e) => onChange(channel, e.target.checked)}
            inputProps={{ 'aria-labelledby': `${id}-label ${id}-${channel}` }}
            data-cy="notifications-settings-toggle"
            data-cy-type={dataCyType}
            data-cy-channel={channel}
          />
        </span>
      </Tooltip>
    </Box>
  );

  return (
    <>
      <Box alignSelf="center">
        <Typography variant="body1" id={`${id}-label`}>
          {label}
        </Typography>
        {description && (
          <Typography variant="body2" color="text.secondary">
            {description}
          </Typography>
        )}
      </Box>
      {inApp ? cell('IN_APP', inApp) : <Box />}
      {cell('EMAIL', email)}
    </>
  );
};
