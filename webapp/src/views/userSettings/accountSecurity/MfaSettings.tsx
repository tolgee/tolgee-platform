import React, { FunctionComponent } from 'react';
import { Box, Button, styled, Typography } from '@mui/material';
import { T } from '@tolgee/react';
import { Link } from 'react-router-dom';
import { useIsEmailVerified, useUser } from 'tg.globalContext/helpers';
import { LINKS } from 'tg.constants/links';

const StyledEnabled = styled('span')`
  color: ${({ theme }) => theme.palette.success.main};
`;

const StyledDisabled = styled('span')`
  color: ${({ theme }) => theme.palette.error.main};
`;

export const MfaSettings: FunctionComponent<
  React.PropsWithChildren<unknown>
> = () => {
  const user = useUser();
  const isEmailVerified = useIsEmailVerified();
  if (!user) return null;

  return (
    <Box>
      <Typography variant="h6">
        <T keyName="account-security-mfa" />
      </Typography>
      <Box
        display="flex"
        justifyContent="space-between"
        alignItems="center"
        mt={2}
      >
        <Box>
          <Typography>
            {user.mfaEnabled ? (
              <T
                keyName="account-security-mfa-status-enabled"
                params={{ b: <StyledEnabled /> }}
              />
            ) : (
              <T
                keyName="account-security-mfa-status-disabled"
                params={{ b: <StyledDisabled /> }}
              />
            )}
          </Typography>
          {user.hasPasskeys && (
            <Typography
              variant="body2"
              color="text.secondary"
              data-cy="mfa-methods-info"
            >
              {user.totpEnabled ? (
                <T
                  keyName="account-security-mfa-methods-totp-and-passkeys"
                  defaultValue="You use an authenticator app and passkeys."
                />
              ) : (
                <T
                  keyName="account-security-mfa-methods-passkeys"
                  defaultValue="You use passkeys. You can also add an authenticator app."
                />
              )}
            </Typography>
          )}
        </Box>
        <Box display="flex" gap={2}>
          {user.mfaEnabled && isEmailVerified && (
            <Button
              variant="outlined"
              color="secondary"
              data-cy="mfa-recovery-button"
              component={Link}
              to={LINKS.USER_ACCOUNT_SECURITY_MFA_RECOVERY.build()}
            >
              <T keyName="account-security-mfa-view-recovery" />
            </Button>
          )}
          {user.totpEnabled && (
            <Button
              variant="outlined"
              color="error"
              data-cy="mfa-disable-button"
              component={Link}
              to={LINKS.USER_ACCOUNT_SECURITY_MFA_DISABLE.build()}
            >
              {user.hasPasskeys ? (
                <T
                  keyName="account-security-mfa-remove-totp-button"
                  defaultValue="Remove authenticator app"
                />
              ) : (
                <T keyName="account-security-mfa-disable-mfa-button" />
              )}
            </Button>
          )}
          {!user.totpEnabled && isEmailVerified && (
            <Button
              variant={user.mfaEnabled ? 'outlined' : 'contained'}
              color="primary"
              data-cy="mfa-enable-button"
              component={Link}
              to={LINKS.USER_ACCOUNT_SECURITY_MFA_ENABLE.build()}
            >
              {user.mfaEnabled ? (
                <T
                  keyName="account-security-mfa-add-totp-button"
                  defaultValue="Add authenticator app"
                />
              ) : (
                <T keyName="account-security-mfa-enable-mfa-button" />
              )}
            </Button>
          )}
        </Box>
      </Box>
    </Box>
  );
};
