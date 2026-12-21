import { Checkbox, FormControlLabel, Tooltip } from '@mui/material';
import { T } from '@tolgee/react';

export const ApiKeyAccountInfoScope = () => (
  <Tooltip
    title={<T keyName="api_key_account_info_scope_hint" />}
    placement="left"
    disableInteractive
  >
    <FormControlLabel
      data-cy="api-key-account-info-scope"
      tabIndex={0}
      control={<Checkbox size="small" sx={{ py: 0.5 }} checked disabled />}
      label={<T keyName="api_key_account_info_scope" />}
    />
  </Tooltip>
);
