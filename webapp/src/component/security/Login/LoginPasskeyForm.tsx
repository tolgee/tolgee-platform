import { RefObject, useEffect, useRef, useState } from 'react';
import { Alert, Typography } from '@mui/material';
import Box from '@mui/material/Box';
import { T, useTranslate } from '@tolgee/react';
import { Passcode } from '@untitled-ui/icons-react';

import LoadingButton from 'tg.component/common/form/LoadingButton';
import { DashboardPage } from 'tg.component/layout/DashboardPage';
import { CompactView } from 'tg.component/layout/CompactView';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import {
  useGlobalActions,
  useGlobalContext,
} from 'tg.globalContext/GlobalContext';
import { getPasskeyAssertion } from 'tg.component/security/passkeys/webauthn';
import {
  PasskeyFailure,
  PasskeyFailureMessage,
  toPasskeyFailure,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';

type Credentials = { username: string; password: string };
type Props = {
  credentialsRef: RefObject<Credentials>;
  totpAvailable: boolean;
  onUseCode: () => void;
  onMfaCancel: () => void;
};

export function LoginPasskeyForm(props: Props) {
  const { t } = useTranslate();
  const { login } = useGlobalActions();
  const loginLoading = useGlobalContext((c) => c.auth.loginLoadable.isLoading);
  const [pending, setPending] = useState(false);
  const [failure, setFailure] = useState<PasskeyFailure>();
  const abortRef = useRef<AbortController>();

  const optionsLoadable = useApiMutation({
    url: '/api/public/mfa/passkey/authentication-options',
    method: 'post',
    fetchOptions: {
      disableAuthRedirect: true,
      disableErrorNotification: true,
      disable404Redirect: true,
      disableAutoErrorHandle: true,
    },
  });

  async function authenticate(automatic: boolean) {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    setPending(true);
    setFailure(undefined);
    const { username, password } = props.credentialsRef.current!;
    try {
      const { challengeId, options } = await optionsLoadable.mutateAsync({
        content: { 'application/json': { username, password } },
      });
      const credential = await getPasskeyAssertion(options, controller.signal);
      await login({ username, password, passkey: { challengeId, credential } });
    } catch (e) {
      if (controller.signal.aborted) {
        return;
      }
      const result = toPasskeyFailure(e);
      if (automatic && result?.kind !== 'api') {
        return;
      }
      setFailure(result);
    } finally {
      if (abortRef.current === controller) {
        abortRef.current = undefined;
        setPending(false);
      }
    }
  }

  useEffect(() => {
    authenticate(true);
    return () => abortRef.current?.abort();
  }, []);

  function leave(callback: () => void) {
    abortRef.current?.abort();
    abortRef.current = undefined;
    callback();
  }

  return (
    <DashboardPage>
      <CompactView
        windowTitle={t('account-security-mfa')}
        title={t('account-security-mfa')}
        alerts={
          failure &&
          !pending && (
            <Alert severity="error" data-cy="login-passkey-error">
              <PasskeyFailureMessage failure={failure} />
            </Alert>
          )
        }
        primaryContent={
          <Box display="flex" flexDirection="column" alignItems="stretch">
            <Typography mb={3}>
              <T
                keyName="login-passkey-message"
                defaultValue="Confirm it's you with your passkey."
              />
            </Typography>
            <LoadingButton
              loading={pending || loginLoading}
              variant="contained"
              color="primary"
              startIcon={<Passcode width={20} height={20} />}
              onClick={() => authenticate(false)}
              data-cy="login-passkey-button"
            >
              <T keyName="passkey-use-button" defaultValue="Use passkey" />
            </LoadingButton>
            <Box
              display="flex"
              flexDirection="column"
              alignItems="center"
              gap={1}
              mt={1}
            >
              <Typography
                variant="body2"
                color="primary"
                role="button"
                sx={{ cursor: 'pointer' }}
                onClick={() => leave(props.onUseCode)}
                data-cy="login-use-code"
              >
                {props.totpAvailable ? (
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
              </Typography>
              <Typography
                variant="body2"
                color="primary"
                role="button"
                sx={{ cursor: 'pointer' }}
                onClick={() => leave(props.onMfaCancel)}
              >
                <T keyName="reset_password_back_to_login" />
              </Typography>
            </Box>
          </Box>
        }
      />
    </DashboardPage>
  );
}
