import { RefObject } from 'react';
import { Alert, Typography } from '@mui/material';
import Box from '@mui/material/Box';
import { T, useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';

import LoadingButton from 'tg.component/common/form/LoadingButton';
import { StandardForm } from 'tg.component/common/form/StandardForm';
import { TextField } from 'tg.component/common/form/fields/TextField';
import { DashboardPage } from 'tg.component/layout/DashboardPage';
import { CompactView } from 'tg.component/layout/CompactView';
import { TranslatedError } from 'tg.translationTools/TranslatedError';
import {
  useGlobalActions,
  useGlobalContext,
} from 'tg.globalContext/GlobalContext';
import { Credentials } from 'tg.component/security/Login/Credentials';

type LoginRequestDto = components['schemas']['LoginRequest'];

type LoginViewTotpProps = {
  credentialsRef: RefObject<Credentials>;
  onMfaCancel: () => void;
  totpEnabled: boolean;
  onUsePasskey?: () => void;
};

export function LoginTotpForm(props: LoginViewTotpProps) {
  const { t } = useTranslate();
  const { login } = useGlobalActions();
  const loginErrorCode = useGlobalContext(
    (c) => c.auth.loginLoadable.error?.code
  );

  const authLoading = useGlobalContext((c) => c.auth.loginLoadable.isLoading);

  return (
    <DashboardPage>
      <CompactView
        windowTitle={t('account-security-mfa')}
        title={t('account-security-mfa')}
        alerts={
          loginErrorCode &&
          loginErrorCode !== 'mfa_enabled' &&
          !authLoading && (
            <Alert severity="error">
              <TranslatedError code={loginErrorCode} />
            </Alert>
          )
        }
        primaryContent={
          <StandardForm
            initialValues={
              {
                username: props.credentialsRef.current!.username,
                password: props.credentialsRef.current!.password,
                otp: '',
              } as LoginRequestDto
            }
            submitButtons={
              <Box mt={2}>
                <Box display="flex" flexDirection="column" alignItems="stretch">
                  <LoadingButton
                    loading={authLoading}
                    variant="contained"
                    color="primary"
                    type="submit"
                    data-cy="login-button"
                  >
                    <T keyName="login_login_button" />
                  </LoadingButton>
                  <Box
                    display="flex"
                    flexDirection="column"
                    alignItems="center"
                    gap={1}
                    mt={1}
                  >
                    {props.onUsePasskey && (
                      <Typography
                        variant="body2"
                        color="primary"
                        role="button"
                        sx={{ cursor: 'pointer' }}
                        onClick={props.onUsePasskey}
                        data-cy="login-use-passkey"
                      >
                        <T
                          keyName="passkey-use-passkey-instead"
                          defaultValue="Use a passkey instead"
                        />
                      </Typography>
                    )}
                    <Typography
                      variant="body2"
                      color="primary"
                      role="button"
                      sx={{ cursor: 'pointer' }}
                      onClick={props.onMfaCancel}
                    >
                      <T keyName="reset_password_back_to_login" />
                    </Typography>
                  </Box>
                </Box>
              </Box>
            }
            onSubmit={(data) => login(data).catch(() => {})}
          >
            <TextField
              name="otp"
              autoFocus
              inputProps={{ 'data-cy': 'login-otp-input' }}
              autoComplete="one-time-code"
              label={
                props.totpEnabled ? (
                  <T keyName="account-security-mfa-otp-code" />
                ) : (
                  <T
                    keyName="mfa-recovery-code-label"
                    defaultValue="Recovery code"
                  />
                )
              }
            />
          </StandardForm>
        }
      />
    </DashboardPage>
  );
}
