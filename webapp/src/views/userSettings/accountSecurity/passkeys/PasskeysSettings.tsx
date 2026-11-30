import { useState } from 'react';
import { Alert, Box, styled, Tooltip, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { useUser } from 'tg.globalContext/helpers';
import { useGlobalActions } from 'tg.globalContext/GlobalContext';
import { BoxLoading } from 'tg.component/common/BoxLoading';
import {
  PasskeyFailureMessage,
  passkeyFailureSeverity,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';
import { PasskeyButton } from 'tg.component/security/passkeys/PasskeyButton';
import { PasskeyItem } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeyItem';
import { PasskeyRenameDialog } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeyRenameDialog';
import { usePasskeyRegistration } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration';

type PasskeyModel = components['schemas']['PasskeyModel'];

const StyledList = styled('div')`
  border: 1px solid ${({ theme }) => theme.palette.divider};
  border-radius: ${({ theme }) => theme.shape.borderRadius * 2}px;
  margin-top: ${({ theme }) => theme.spacing(2)};
`;

export const PasskeysSettings = () => {
  const user = useUser();
  const { refetchInitialData } = useGlobalActions();
  const { t } = useTranslate();
  const [renaming, setRenaming] = useState<PasskeyModel>();

  const passkeysLoadable = useApiQuery({
    url: '/v2/user/passkeys',
    method: 'get',
  });

  const { adding, failure, supported, addPasskey } = usePasskeyRegistration({
    onRegistered: () =>
      Promise.all([passkeysLoadable.refetch(), refetchInitialData()]),
  });

  const passkeys = passkeysLoadable.data?._embedded?.passkeys ?? [];

  if (!user) return null;

  const addButton = (
    <PasskeyButton
      variant={passkeys.length ? 'outlined' : 'contained'}
      color="primary"
      pending={adding}
      disabled={!supported}
      onClick={addPasskey}
      data-cy="passkey-add-button"
    >
      <T keyName="passkey-add-button" defaultValue="Add passkey" />
    </PasskeyButton>
  );

  return (
    <Box data-cy="passkeys-settings">
      <Typography variant="h6" mt={4}>
        <T keyName="account-security-passkeys" defaultValue="Passkeys" />
      </Typography>
      <Box
        display="flex"
        justifyContent="space-between"
        alignItems="center"
        gap={2}
        mt={2}
      >
        <Typography>
          <T
            keyName="account-security-passkeys-description"
            defaultValue="Sign in with your fingerprint, face or device screen lock instead of your password and 2FA code."
          />
        </Typography>
        <Box flexShrink={0}>
          {supported ? (
            addButton
          ) : (
            <Tooltip
              title={t(
                'passkey-not-supported-hint',
                'Your browser does not support passkeys.'
              )}
            >
              <span data-cy="passkey-not-supported">{addButton}</span>
            </Tooltip>
          )}
        </Box>
      </Box>

      {failure && !adding && (
        <Alert
          severity={passkeyFailureSeverity(failure)}
          sx={{ mt: 2 }}
          data-cy="passkey-add-error"
        >
          <PasskeyFailureMessage failure={failure} />
        </Alert>
      )}

      {passkeysLoadable.isLoading ? (
        <BoxLoading />
      ) : (
        passkeys.length > 0 && (
          <StyledList data-cy="passkeys-list">
            {passkeys.map((passkey) => (
              <PasskeyItem
                key={passkey.id}
                passkey={passkey}
                onRename={() => setRenaming(passkey)}
                onDeleted={() => {
                  passkeysLoadable.refetch();
                  refetchInitialData();
                }}
              />
            ))}
          </StyledList>
        )
      )}

      {renaming && (
        <PasskeyRenameDialog
          passkey={renaming}
          onClose={() => setRenaming(undefined)}
        />
      )}
    </Box>
  );
};
