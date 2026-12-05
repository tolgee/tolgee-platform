import { Alert, Box, Button } from '@mui/material';
import { T } from '@tolgee/react';

import { PasskeyButton } from 'tg.component/security/passkeys/PasskeyButton';
import { PasskeyRegistration } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration';

type Props = {
  registration: PasskeyRegistration;
  onClose: () => void;
};

export const CreatePasskeyStep = ({ registration, onClose }: Props) => {
  const { creating, failure } = registration;

  return (
    <>
      {!failure && (
        <Alert severity="success" data-cy="passkey-add-confirmed">
          <T
            keyName="passkey-add-create-message"
            defaultValue="Confirmed. Create your passkey now."
          />
        </Alert>
      )}
      <Box display="flex" justifyContent="flex-end" gap={1}>
        <Button
          onClick={onClose}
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
    </>
  );
};
