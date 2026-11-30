import { useEffect, useRef, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Dialog,
  DialogContent,
  DialogTitle,
  Link,
  Typography,
} from '@mui/material';
import { T } from '@tolgee/react';
import { Passcode } from '@untitled-ui/icons-react';

import { useConfig, useUser } from 'tg.globalContext/helpers';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { StandardForm } from './common/form/StandardForm';
import { TextField } from './common/form/fields/TextField';
import LoadingButton from './common/form/LoadingButton';
import { useLoadingRegister } from './GlobalLoading';
import {
  useGlobalActions,
  useGlobalContext,
} from 'tg.globalContext/GlobalContext';
import { components } from 'tg.service/apiSchema.generated';
import {
  getPasskeyAssertion,
  isWebAuthnSupported,
} from './security/passkeys/webauthn';
import {
  PasskeyFailure,
  PasskeyFailureMessage,
  toPasskeyFailure,
} from './security/passkeys/PasskeyFailureMessage';
type SuperTokenRequest = components['schemas']['SuperTokenRequest'];

export const SensitiveOperationAuthDialog = () => {
  const { superTokenRequestCancel, superTokenRequestSuccess } =
    useGlobalActions();
  const dialogOpen = useGlobalContext((c) => c.auth.superTokenNeeded);
  const user = useUser();
  const config = useConfig();

  const passkeyAvailable = Boolean(
    config.passkeysEnabled && user?.hasPasskeys && isWebAuthnSupported()
  );
  const [codeMode, setCodeMode] = useState(false);
  const [passkeyPending, setPasskeyPending] = useState(false);
  const [passkeyFailure, setPasskeyFailure] = useState<PasskeyFailure>();
  const abortRef = useRef<AbortController>();
  const showPasskey = passkeyAvailable && !codeMode;

  const superTokenMutation = useApiMutation({
    url: '/v2/user/generate-super-token',
    method: 'post',

    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  const passkeyOptionsMutation = useApiMutation({
    url: '/v2/user/passkeys/authentication-options',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  // prevent loading indicator as original requests are pending in the background
  // but we are not interested in those
  useLoadingRegister(dialogOpen && !superTokenMutation.isLoading);

  function abortPasskey() {
    abortRef.current?.abort();
    abortRef.current = undefined;
    setPasskeyPending(false);
  }

  async function authenticateWithPasskey(automatic: boolean) {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    setPasskeyPending(true);
    setPasskeyFailure(undefined);
    try {
      const { challengeId, options } = await passkeyOptionsMutation.mutateAsync(
        {}
      );
      const credential = await getPasskeyAssertion(options, controller.signal);
      const response = await superTokenMutation.mutateAsync({
        content: {
          'application/json': { passkey: { challengeId, credential } },
        },
      });
      superTokenRequestSuccess(response.accessToken!);
    } catch (e) {
      if (controller.signal.aborted) {
        return;
      }
      const failure = toPasskeyFailure(e);
      if (automatic && failure?.kind !== 'api') {
        return;
      }
      setPasskeyFailure(failure);
    } finally {
      if (abortRef.current === controller) {
        abortRef.current = undefined;
        setPasskeyPending(false);
      }
    }
  }

  useEffect(() => {
    if (!dialogOpen) {
      abortPasskey();
      setCodeMode(false);
      setPasskeyFailure(undefined);
      superTokenMutation.reset();
    }
  }, [dialogOpen]);

  const onDialogEntered = () => {
    if (passkeyAvailable) {
      authenticateWithPasskey(true);
    }
  };

  const onCancel = () => {
    abortPasskey();
    superTokenRequestCancel();
  };

  const switchToCode = () => {
    abortPasskey();
    setPasskeyFailure(undefined);
    superTokenMutation.reset();
    setCodeMode(true);
  };

  const switchToPasskey = () => {
    superTokenMutation.reset();
    setCodeMode(false);
    authenticateWithPasskey(false);
  };

  return (
    <Dialog
      open={dialogOpen}
      TransitionProps={{ onEntered: onDialogEntered }}
      data-cy="sensitive-protection-dialog"
    >
      <DialogTitle>
        <T keyName="sensitive-authentication-dialog-title" />
      </DialogTitle>
      <DialogContent>
        <Typography variant="body2">
          <T keyName="sensitive-authentication-message" />
        </Typography>
        {showPasskey ? (
          <Box display="flex" flexDirection="column" gap={2} mt={2}>
            {passkeyFailure && (
              <Alert severity="error" data-cy="sensitive-dialog-passkey-error">
                <PasskeyFailureMessage failure={passkeyFailure} />
              </Alert>
            )}
            <LoadingButton
              variant="contained"
              color="primary"
              loading={passkeyPending}
              startIcon={<Passcode width={20} height={20} />}
              onClick={() => authenticateWithPasskey(false)}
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
                onClick={switchToCode}
                data-cy="sensitive-dialog-use-code"
              >
                {user?.totpEnabled ? (
                  <T
                    keyName="passkey-use-code-instead"
                    defaultValue="Use a 2FA code or recovery code instead"
                  />
                ) : (
                  <T
                    keyName="passkey-use-recovery-code-instead"
                    defaultValue="Use a recovery code instead"
                  />
                )}
              </Link>
              <Button onClick={onCancel} data-cy="global-form-cancel-button">
                <T keyName="global_cancel_button" />
              </Button>
            </Box>
          </Box>
        ) : (
          <StandardForm
            rootSx={{ mb: 0 }}
            submitButtonInner={<T keyName="sensitive-auth-submit-button" />}
            saveActionLoadable={superTokenMutation}
            onCancel={onCancel}
            initialValues={
              { otp: '', password: '' } satisfies SuperTokenRequest
            }
            onSubmit={(values: SuperTokenRequest) => {
              superTokenMutation.mutate(
                { content: { 'application/json': values } },
                {
                  onSuccess(res) {
                    superTokenRequestSuccess(res.accessToken!);
                  },
                }
              );
            }}
          >
            <Box mb={2}>
              {user?.mfaEnabled ? (
                <>
                  <Typography variant="body2">
                    {user.totpEnabled ? (
                      <T keyName="sensitive-dialog-provide-2fa-code" />
                    ) : (
                      <T
                        keyName="sensitive-dialog-provide-recovery-code"
                        defaultValue="Provide one of your recovery codes."
                      />
                    )}
                  </Typography>
                  <TextField
                    inputProps={{
                      'data-cy': 'sensitive-dialog-otp-input',
                    }}
                    name="otp"
                    label={
                      user.totpEnabled ? (
                        <T keyName="account-security-mfa-otp-code" />
                      ) : (
                        <T
                          keyName="mfa-recovery-code-label"
                          defaultValue="Recovery code"
                        />
                      )
                    }
                    variant="standard"
                  />
                </>
              ) : (
                <TextField
                  inputProps={{
                    'data-cy': 'sensitive-dialog-password-input',
                  }}
                  name="password"
                  type="password"
                  label={<T keyName="login_password_label" />}
                  variant="standard"
                />
              )}
              {passkeyAvailable && (
                <Link
                  component="button"
                  type="button"
                  variant="body2"
                  onClick={switchToPasskey}
                  data-cy="sensitive-dialog-use-passkey"
                  sx={{ mt: 1, display: 'block' }}
                >
                  <T
                    keyName="passkey-use-passkey-instead"
                    defaultValue="Use a passkey instead"
                  />
                </Link>
              )}
            </Box>
          </StandardForm>
        )}
      </DialogContent>
    </Dialog>
  );
};
