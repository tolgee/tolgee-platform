import { Alert, Box, Dialog, DialogContent, DialogTitle } from '@mui/material';
import { T } from '@tolgee/react';

import {
  PasskeyFailureMessage,
  passkeyFailureSeverity,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';
import { PasskeyRegistration } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration';
import { CreatePasskeyStep } from 'tg.views/userSettings/accountSecurity/passkeys/CreatePasskeyStep';
import { ConfirmIdentityStep } from 'tg.views/userSettings/accountSecurity/passkeys/ConfirmIdentityStep';

type Props = {
  registration: PasskeyRegistration;
};

export const AddPasskeyDialog = ({ registration }: Props) => {
  const { step, failure, creating } = registration;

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
        <Box display="flex" flexDirection="column" gap={2}>
          {failure && (
            <Alert
              severity={passkeyFailureSeverity(failure)}
              data-cy="passkey-add-error"
            >
              <PasskeyFailureMessage failure={failure} />
            </Alert>
          )}
          {step === 'create' ? (
            <CreatePasskeyStep
              registration={registration}
              onClose={handleClose}
            />
          ) : (
            <ConfirmIdentityStep registration={registration} />
          )}
        </Box>
      </DialogContent>
    </Dialog>
  );
};
