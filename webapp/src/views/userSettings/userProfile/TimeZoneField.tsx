import { Autocomplete } from '@mui/material';
import { useField } from 'formik';
import { T } from '@tolgee/react';

import { TextField } from 'tg.component/common/TextField';
import { timeZoneLabel } from 'tg.views/userSettings/userProfile/timeZoneLabel';

const supportedZones = Intl.supportedValuesOf('timeZone');
const TIME_ZONES = supportedZones.includes('UTC')
  ? supportedZones
  : ['UTC', ...supportedZones];
const LABELS = new Map(TIME_ZONES.map((zone) => [zone, timeZoneLabel(zone)]));

export const TimeZoneField = () => {
  const [field, , helpers] = useField<string | null>('timeZone');

  return (
    <Autocomplete
      data-cy="user-profile-time-zone"
      options={TIME_ZONES}
      value={field.value || null}
      onChange={(_, value) => helpers.setValue(value)}
      getOptionLabel={(option) => LABELS.get(option) ?? option}
      renderOption={(props, option) => (
        <li
          {...props}
          key={option}
          data-cy="user-profile-time-zone-option"
          data-cy-zone={option}
        >
          {LABELS.get(option) ?? option}
        </li>
      )}
      renderInput={(params) => (
        <TextField
          {...params}
          label={
            <T keyName="user_profile_time_zone" defaultValue="Time zone" />
          }
          placeholder="UTC"
        />
      )}
    />
  );
};
