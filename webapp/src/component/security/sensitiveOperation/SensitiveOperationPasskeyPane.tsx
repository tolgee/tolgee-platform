import { Alert, Box, Button, Link } from '@mui/material';
import { LoadingButton } from '@mui/lab';
import { T } from '@tolgee/react';
import { Fingerprint01 } from '@untitled-ui/icons-react';

import { useApiMutation } from 'tg.service/http/useQueryApi';
import { useLoadingRegister } from 'tg.component/GlobalLoading';
import {
  PasskeyFailureMessage,
  passkeyFailureSeverity,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';
import { usePasskeyAssertion } from 'tg.component/security/passkeys/usePasskeyAssertion';

type Props = {
  mfaEnabled: boolean;
  onSuccess: (accessToken: string) => void;
  onUseCode: () => void;
  onCancel: () => void;
};

export const SensitiveOperationPasskeyPane = ({
  mfaEnabled,
  onSuccess,
  onUseCode,
  onCancel,
}: Props) => {
  const superTokenMutation = useApiMutation({
    url: '/v2/user/generate-super-token',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  // prevent loading indicator as original requests are pending in the background
  // but we are not interested in those
  useLoadingRegister(!superTokenMutation.isLoading);

  const passkeyOptionsMutation = useApiMutation({
    url: '/v2/user/passkeys/authentication-options',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  const { pending, failure, start, abort } = usePasskeyAssertion({
    fetchOptions: () => passkeyOptionsMutation.mutateAsync({}),
    submit: async (passkey) => {
      const response = await superTokenMutation.mutateAsync({
        content: { 'application/json': { passkey } },
      });
      onSuccess(response.accessToken!);
    },
    startAutomatically: true,
  });

  function leave(callback: () => void) {
    abort();
    callback();
  }

  return (
    <Box display="flex" flexDirection="column" gap={2} mt={2}>
      {failure && (
        <Alert
          severity={passkeyFailureSeverity(failure)}
          data-cy="sensitive-dialog-passkey-error"
        >
          <PasskeyFailureMessage failure={failure} />
        </Alert>
      )}
      <LoadingButton
        variant="contained"
        color="primary"
        loading={pending}
        loadingPosition="start"
        startIcon={<Fingerprint01 width={20} height={20} />}
        onClick={() => start()}
        data-cy="sensitive-dialog-passkey-button"
      >
        <T keyName="passkey-use-button" defaultValue="Use passkey" />
      </LoadingButton>
      <Box
        display="flex"
        justifyContent="space-between"
        alignItems="center"
        gap={2}
      >
        <Link
          component="button"
          type="button"
          variant="body2"
          onClick={() => leave(onUseCode)}
          data-cy="sensitive-dialog-use-code"
        >
          {mfaEnabled ? (
            <T
              keyName="sensitive-dialog-use-2fa-code-instead"
              defaultValue="Use a 2FA code instead"
            />
          ) : (
            <T
              keyName="sensitive-dialog-use-password-instead"
              defaultValue="Use your password instead"
            />
          )}
        </Link>
        <Button
          onClick={() => leave(onCancel)}
          data-cy="global-form-cancel-button"
        >
          <T keyName="global_cancel_button" />
        </Button>
      </Box>
    </Box>
  );
};
