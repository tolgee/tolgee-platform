import { useState } from 'react';
import { Box, Typography } from '@mui/material';
import { T } from '@tolgee/react';

import { useUser } from 'tg.globalContext/helpers';
import { ConfirmIdentityForm } from 'tg.component/security/sensitiveOperation/ConfirmIdentityForm';
import { PasskeyRegistration } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration';

type Props = {
  registration: PasskeyRegistration;
};

export const ConfirmIdentityStep = ({ registration }: Props) => {
  const user = useUser();
  const [serverAsksForOtp, setServerAsksForOtp] = useState(false);
  const askOtp = Boolean(user?.mfaEnabled) || serverAsksForOtp;

  return (
    <Box>
      <Typography variant="body2" mb={2}>
        <T
          keyName="passkey-add-confirm-message"
          defaultValue="A passkey is a new way to sign in to your account, so confirm it's you first."
        />
      </Typography>
      <ConfirmIdentityForm
        askPassword
        askOtp={askOtp}
        otpHint={
          <span data-cy="passkey-add-otp-hint">
            <T
              keyName="passkey-add-confirm-otp-hint"
              defaultValue="Enter the code from your authenticator app. Recovery codes are not accepted here."
            />
          </span>
        }
        submitLabel={
          <T keyName="passkey-add-confirm-submit" defaultValue="Continue" />
        }
        saveActionLoadable={registration.confirmLoadable}
        onSubmit={({ password, otp }) => {
          registration
            .confirm({ password, otp: askOtp ? otp : undefined })
            .catch((e) => {
              if (e?.code === 'mfa_enabled') setServerAsksForOtp(true);
            });
        }}
        onCancel={registration.close}
      />
    </Box>
  );
};
