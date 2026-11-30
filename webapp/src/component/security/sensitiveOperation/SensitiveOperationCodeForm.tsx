import { Box, Link, Typography } from '@mui/material';
import { T } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { useLoadingRegister } from 'tg.component/GlobalLoading';
import { StandardForm } from 'tg.component/common/form/StandardForm';
import { TextField } from 'tg.component/common/form/fields/TextField';

type SuperTokenRequest = components['schemas']['SuperTokenRequest'];

type Props = {
  mfaEnabled: boolean;
  onSuccess: (accessToken: string) => void;
  onCancel: () => void;
  onUsePasskey?: () => void;
};

export const SensitiveOperationCodeForm = ({
  mfaEnabled,
  onSuccess,
  onCancel,
  onUsePasskey,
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

  return (
    <StandardForm
      rootSx={{ mb: 0 }}
      submitButtonInner={<T keyName="sensitive-auth-submit-button" />}
      saveActionLoadable={superTokenMutation}
      onCancel={onCancel}
      initialValues={{ otp: '', password: '' } satisfies SuperTokenRequest}
      onSubmit={(values: SuperTokenRequest) => {
        superTokenMutation.mutate(
          { content: { 'application/json': values } },
          {
            onSuccess(res) {
              onSuccess(res.accessToken!);
            },
          }
        );
      }}
    >
      <Box mb={2}>
        {mfaEnabled ? (
          <>
            <Typography variant="body2">
              <T keyName="sensitive-dialog-provide-2fa-code" />
            </Typography>
            <TextField
              inputProps={{
                'data-cy': 'sensitive-dialog-otp-input',
              }}
              name="otp"
              label={<T keyName="account-security-mfa-otp-code" />}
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
        {onUsePasskey && (
          <Link
            component="button"
            type="button"
            variant="body2"
            onClick={onUsePasskey}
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
  );
};
