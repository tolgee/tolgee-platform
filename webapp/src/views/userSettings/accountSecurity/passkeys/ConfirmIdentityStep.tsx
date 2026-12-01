import { useEffect, useState } from 'react';
import { Box, Typography } from '@mui/material';
import { T } from '@tolgee/react';

import { useUser } from 'tg.globalContext/helpers';
import { ConfirmIdentityForm } from 'tg.component/security/sensitiveOperation/ConfirmIdentityForm';
import { ConfirmIdentityPasskeyPane } from 'tg.component/security/sensitiveOperation/ConfirmIdentityPasskeyPane';
import { PasskeyRegistration } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration';

type Props = {
  registration: PasskeyRegistration;
};

export const ConfirmIdentityStep = ({ registration }: Props) => {
  const user = useUser();
  const hasPasskeys = Boolean(user?.hasPasskeys);
  const mfaEnabled = Boolean(user?.mfaEnabled);
  const [passwordMode, setPasswordMode] = useState(false);

  useEffect(() => {
    if (!registration.step) setPasswordMode(false);
  }, [registration.step]);

  function showPasswordForm() {
    registration.clearConfirmError();
    setPasswordMode(true);
  }

  function showPasskeyPane() {
    registration.clearConfirmError();
    setPasswordMode(false);
  }

  return (
    <Box>
      <Typography variant="body2" mb={2}>
        <T
          keyName="passkey-add-confirm-message"
          defaultValue="A passkey is a new way to sign in to your account, so confirm it's you first."
        />
      </Typography>
      {hasPasskeys && !passwordMode ? (
        <ConfirmIdentityPasskeyPane
          submit={(passkey) => registration.confirm({ passkey })}
          fallbackLabel={
            <T
              keyName="sensitive-dialog-use-password-instead"
              defaultValue="Use your password instead"
            />
          }
          onUseFallback={showPasswordForm}
          onCancel={registration.close}
        />
      ) : (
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
          onUsePasskey={hasPasskeys ? showPasskeyPane : undefined}
        />
      )}
    </Box>
  );
};
