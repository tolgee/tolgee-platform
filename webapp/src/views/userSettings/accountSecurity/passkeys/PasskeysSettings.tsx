import { useState } from 'react';
import { Box, Tooltip, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';
import { useUser } from 'tg.globalContext/helpers';
import { useGlobalActions } from 'tg.globalContext/GlobalContext';
import { BoxLoading } from 'tg.component/common/BoxLoading';
import { PasskeyButton } from 'tg.component/security/passkeys/PasskeyButton';
import { PasskeyList } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeyList';
import { AddPasskeyDialog } from 'tg.views/userSettings/accountSecurity/passkeys/AddPasskeyDialog';
import { PasskeyRenameDialog } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeyRenameDialog';
import { usePasskeyRegistration } from 'tg.views/userSettings/accountSecurity/passkeys/usePasskeyRegistration';

type PasskeyModel = components['schemas']['PasskeyModel'];

export const PasskeysSettings = () => {
  const user = useUser();
  const { refetchInitialData } = useGlobalActions();
  const { t } = useTranslate();
  const [renaming, setRenaming] = useState<PasskeyModel>();

  const passkeysLoadable = useApiQuery({
    url: '/v2/user/passkeys',
    method: 'get',
  });

  const registration = usePasskeyRegistration({
    onRegistered: () =>
      Promise.all([passkeysLoadable.refetch(), refetchInitialData()]),
  });

  const passkeys = passkeysLoadable.data?._embedded?.passkeys ?? [];

  if (!user) return null;

  const addButton = (
    <PasskeyButton
      variant={passkeys.length ? 'outlined' : 'contained'}
      color="primary"
      pending={false}
      disabled={!registration.supported}
      onClick={registration.open}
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
          {registration.supported ? (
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

      {passkeysLoadable.isLoading ? (
        <BoxLoading />
      ) : (
        passkeys.length > 0 && (
          <PasskeyList passkeys={passkeys} onRename={setRenaming} />
        )
      )}

      <AddPasskeyDialog registration={registration} />

      {renaming && (
        <PasskeyRenameDialog
          passkey={renaming}
          onClose={() => setRenaming(undefined)}
        />
      )}
    </Box>
  );
};
