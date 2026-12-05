import { ReactNode } from 'react';
import { Box, Link } from '@mui/material';
import { T } from '@tolgee/react';

import {
  LoadableType,
  StandardForm,
} from 'tg.component/common/form/StandardForm';
import { TextField } from 'tg.component/common/form/fields/TextField';

export type ConfirmIdentityValues = { password: string; otp: string };

type Props = {
  askPassword: boolean;
  askOtp: boolean;
  otpHint?: ReactNode;
  intro?: ReactNode;
  submitLabel: ReactNode;
  saveActionLoadable: LoadableType;
  onSubmit: (values: ConfirmIdentityValues) => void;
  onCancel: () => void;
  onUsePasskey?: () => void;
};

export const ConfirmIdentityForm = ({
  askPassword,
  askOtp,
  otpHint,
  intro,
  submitLabel,
  saveActionLoadable,
  onSubmit,
  onCancel,
  onUsePasskey,
}: Props) => {
  return (
    <StandardForm
      rootSx={{ mb: 0 }}
      submitButtonInner={submitLabel}
      saveActionLoadable={saveActionLoadable}
      onCancel={onCancel}
      initialValues={{ otp: '', password: '' } satisfies ConfirmIdentityValues}
      onSubmit={onSubmit}
    >
      <Box display="flex" flexDirection="column" gap={2} mb={3}>
        {intro}
        {askPassword && (
          <TextField
            inputProps={{
              'data-cy': 'sensitive-dialog-password-input',
            }}
            name="password"
            type="password"
            autoComplete="current-password"
            label={<T keyName="login_password_label" />}
            variant="standard"
            minHeight={false}
          />
        )}
        {askOtp && (
          <TextField
            inputProps={{
              'data-cy': 'sensitive-dialog-otp-input',
            }}
            name="otp"
            autoComplete="one-time-code"
            label={<T keyName="account-security-mfa-otp-code" />}
            helperText={otpHint}
            variant="standard"
            minHeight={false}
          />
        )}
        {onUsePasskey && (
          <Link
            component="button"
            type="button"
            variant="body2"
            onClick={onUsePasskey}
            data-cy="sensitive-dialog-use-passkey"
            sx={{ alignSelf: 'flex-start' }}
          >
            <T
              keyName="passkey-use-passkey-instead"
              defaultValue="Use a passkey instead"
            />
          </Link>
        )}
      </Box>
    </StandardForm>
  );
};
