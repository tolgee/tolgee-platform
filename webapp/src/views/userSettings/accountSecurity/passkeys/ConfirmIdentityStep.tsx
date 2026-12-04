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
  const mfaEnabled = Boolean(user?.mfaEnabled);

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
        askOtp={mfaEnabled}
        submitLabel={
          <T keyName="passkey-add-confirm-submit" defaultValue="Continue" />
        }
        saveActionLoadable={registration.confirmLoadable}
        onSubmit={({ password, otp }) => {
          registration
            .confirm({ password, otp: mfaEnabled ? otp : undefined })
            .catch(() => {});
        }}
        onCancel={registration.close}
      />
    </Box>
  );
};
