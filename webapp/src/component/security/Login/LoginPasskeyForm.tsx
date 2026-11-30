import { RefObject } from 'react';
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
import { PasskeyFailureMessage } from 'tg.component/security/passkeys/PasskeyFailureMessage';
import { usePasskeyAssertion } from 'tg.component/security/passkeys/usePasskeyAssertion';
import { Credentials } from 'tg.component/security/Login/Credentials';

type Props = {
  credentialsRef: RefObject<Credentials>;
  totpEnabled: boolean;
  onUseCode: () => void;
  onMfaCancel: () => void;
};

export function LoginPasskeyForm(props: Props) {
  const { t } = useTranslate();
  const { login } = useGlobalActions();
  const loginLoading = useGlobalContext((c) => c.auth.loginLoadable.isLoading);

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

  const { pending, failure, start, abort } = usePasskeyAssertion({
    fetchOptions: () =>
      optionsLoadable.mutateAsync({
        content: { 'application/json': props.credentialsRef.current! },
      }),
    submit: (passkey) => login({ ...props.credentialsRef.current!, passkey }),
    startAutomatically: true,
  });

  function leave(callback: () => void) {
    abort();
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
              onClick={() => start()}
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
                {props.totpEnabled ? (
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
