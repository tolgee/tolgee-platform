import { useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Dialog,
  DialogContent,
  DialogTitle,
  Typography,
} from '@mui/material';
import { T } from '@tolgee/react';

import { useUser } from 'tg.globalContext/helpers';
import {
  PasskeyFailureMessage,
  passkeyFailureSeverity,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';
import { PasskeyButton } from 'tg.component/security/passkeys/PasskeyButton';
import { ConfirmIdentityForm } from 'tg.component/security/sensitiveOperation/ConfirmIdentityForm';
import { ConfirmIdentityPasskeyPane } from 'tg.component/security/sensitiveOperation/ConfirmIdentityPasskeyPane';
import { PasskeyRegistration } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration';

type Props = {
  registration: PasskeyRegistration;
};

export const AddPasskeyDialog = ({ registration }: Props) => {
  const user = useUser();
  const { step, failure, creating, confirmLoadable } = registration;
  const hasPasskeys = Boolean(user?.hasPasskeys);
  const [passwordMode, setPasswordMode] = useState(false);

  useEffect(() => {
    if (!step) setPasswordMode(false);
  }, [step]);

  function switchMode(toPassword: boolean) {
    registration.clearConfirmError();
    setPasswordMode(toPassword);
  }

  function handleClose() {
    if (!creating) registration.close();
  }

  return (
    <Dialog
      open={Boolean(step)}
      onClose={handleClose}
      fullWidth
      maxWidth="xs"
      data-cy="passkey-add-dialog"
      data-cy-step={step}
    >
      <DialogTitle>
        {step === 'create' ? (
          <T
            keyName="passkey-add-create-title"
            defaultValue="Create your passkey"
          />
        ) : (
          <T
            keyName="passkey-add-confirm-title"
            defaultValue="Confirm it's you"
          />
        )}
      </DialogTitle>
      <DialogContent>
        {step === 'create' ? (
          <Box display="flex" flexDirection="column" gap={2}>
            <Alert severity="success" data-cy="passkey-add-confirmed">
              <T
                keyName="passkey-add-create-message"
                defaultValue="Confirmed. Create your passkey now."
              />
            </Alert>
            {failure && (
              <Alert
                severity={passkeyFailureSeverity(failure)}
                data-cy="passkey-add-error"
              >
                <PasskeyFailureMessage failure={failure} />
              </Alert>
            )}
            <Box display="flex" justifyContent="flex-end" gap={1}>
              <Button
                onClick={handleClose}
                disabled={creating}
                data-cy="global-form-cancel-button"
              >
                <T keyName="global_cancel_button" />
              </Button>
              <PasskeyButton
                variant="contained"
                color="primary"
                pending={creating}
                onClick={registration.createPasskey}
                data-cy="passkey-add-create-button"
              >
                <T
                  keyName="passkey-add-create-button"
                  defaultValue="Create passkey"
                />
              </PasskeyButton>
            </Box>
          </Box>
        ) : (
          <>
            <Typography variant="body2" mb={2}>
              <T
                keyName="passkey-add-confirm-message"
                defaultValue="A passkey is a new way to sign in to your account, so confirm it's you first."
              />
            </Typography>
            {failure && (
              <Alert
                severity={passkeyFailureSeverity(failure)}
                sx={{ mb: 2 }}
                data-cy="passkey-add-error"
              >
                <PasskeyFailureMessage failure={failure} />
              </Alert>
            )}
            {hasPasskeys && !passwordMode ? (
              <ConfirmIdentityPasskeyPane
                submit={(passkey) => registration.confirm({ passkey })}
                useCodeLabel={
                  <T
                    keyName="sensitive-dialog-use-password-instead"
                    defaultValue="Use your password instead"
                  />
                }
                onUseCode={() => switchMode(true)}
                onCancel={registration.close}
              />
            ) : (
              <ConfirmIdentityForm
                askPassword
                askOtp={Boolean(user?.mfaEnabled)}
                submitLabel={
                  <T
                    keyName="passkey-add-confirm-submit"
                    defaultValue="Continue"
                  />
                }
                saveActionLoadable={confirmLoadable}
                onSubmit={({ password, otp }) => {
                  registration
                    .confirm({
                      password,
                      otp: user?.mfaEnabled ? otp : undefined,
                    })
                    .catch(() => {});
                }}
                onCancel={registration.close}
                onUsePasskey={hasPasskeys ? () => switchMode(false) : undefined}
              />
            )}
          </>
        )}
      </DialogContent>
    </Dialog>
  );
};
