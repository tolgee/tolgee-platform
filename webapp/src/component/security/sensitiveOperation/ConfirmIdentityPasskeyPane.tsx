import { ReactNode } from 'react';
import { Alert, Box, Button, Link } from '@mui/material';
import { T } from '@tolgee/react';

import { useApiMutation } from 'tg.service/http/useQueryApi';
import {
  PasskeyFailureMessage,
  passkeyFailureSeverity,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';
import {
  PasskeyAssertion,
  usePasskeyAssertion,
} from 'tg.component/security/passkeys/usePasskeyAssertion';
import { PasskeyButton } from 'tg.component/security/passkeys/PasskeyButton';

type Props = {
  submit: (assertion: PasskeyAssertion) => Promise<unknown>;
  startAutomatically?: boolean;
  fallbackLabel: ReactNode;
  onUseFallback: () => void;
  onCancel: () => void;
};

export const ConfirmIdentityPasskeyPane = ({
  submit,
  startAutomatically,
  fallbackLabel,
  onUseFallback,
  onCancel,
}: Props) => {
  const passkeyOptionsMutation = useApiMutation({
    url: '/v2/user/passkeys/authentication-options',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  const { pending, failure, start, abort } = usePasskeyAssertion({
    fetchOptions: () => passkeyOptionsMutation.mutateAsync({}),
    submit,
    startAutomatically,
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
      <PasskeyButton
        variant="contained"
        color="primary"
        pending={pending}
        onClick={() => start()}
        data-cy="sensitive-dialog-passkey-button"
      >
        <T keyName="passkey-use-button" defaultValue="Use passkey" />
      </PasskeyButton>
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
          onClick={() => leave(onUseFallback)}
          data-cy="sensitive-dialog-use-code"
        >
          {fallbackLabel}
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
