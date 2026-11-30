import { useState } from 'react';
import { Alert, Box, styled, Tooltip, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { useUser } from 'tg.globalContext/helpers';
import { useGlobalActions } from 'tg.globalContext/GlobalContext';
import { messageService } from 'tg.service/MessageService';
import { tokenService } from 'tg.service/TokenService';
import { BoxLoading } from 'tg.component/common/BoxLoading';
import {
  createPasskeyCredential,
  isWebAuthnSupported,
  signalUnknownPasskey,
} from 'tg.component/security/passkeys/webauthn';
import {
  PasskeyFailure,
  PasskeyFailureMessage,
  passkeyFailureSeverity,
  toPasskeyFailure,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';
import { PasskeyButton } from 'tg.component/security/passkeys/PasskeyButton';
import { usePrefetchedChallenge } from 'tg.component/security/passkeys/usePrefetchedChallenge';
import { currentPasskeyDevice } from 'tg.component/security/passkeys/passkeyDevice';
import { PasskeyItem } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeyItem';
import { PasskeyRenameDialog } from 'tg.views/userSettings/accountSecurity/passkeys/PasskeyRenameDialog';

type PasskeyModel = components['schemas']['PasskeyModel'];
type PasskeyRegistrationOptions =
  components['schemas']['PasskeyRegistrationOptionsModel'];

const StyledList = styled('div')`
  border: 1px solid ${({ theme }) => theme.palette.divider};
  border-radius: ${({ theme }) => theme.shape.borderRadius * 2}px;
  margin-top: ${({ theme }) => theme.spacing(2)};
`;

const SUPER_TOKEN_MIN_REMAINING_MS = 60 * 1000;

export const PasskeysSettings = () => {
  const user = useUser();
  const { refetchInitialData, waitForSuperToken } = useGlobalActions();
  const { t } = useTranslate();
  const [adding, setAdding] = useState(false);
  const [failure, setFailure] = useState<PasskeyFailure>();
  const [renaming, setRenaming] = useState<PasskeyModel>();
  const supported = isWebAuthnSupported();

  const passkeysLoadable = useApiQuery({
    url: '/v2/user/passkeys',
    method: 'get',
  });

  const optionsLoadable = useApiMutation({
    url: '/v2/user/passkeys/registration-options',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  const registrationChallenge = usePrefetchedChallenge(
    () => optionsLoadable.mutateAsync({}),
    supported
  );

  const registerLoadable = useApiMutation({
    url: '/v2/user/passkeys',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
    },
  });

  const passkeys = passkeysLoadable.data?._embedded?.passkeys ?? [];

  function defaultName() {
    const device = currentPasskeyDevice();
    if (!device) return undefined;
    if (!device.os) return device.browser;
    return t('passkey-default-name', '{browser} on {os}', {
      browser: device.browser,
      os: device.os,
    });
  }

  function addPasskey() {
    if (adding) return;
    setFailure(undefined);
    if (needsStepUp()) {
      stepUpFirst();
      return;
    }
    const prefetched = registrationChallenge.fresh();
    if (prefetched) {
      register(prefetched);
      return;
    }
    setAdding(true);
    registrationChallenge.obtain().then(
      () => {
        setAdding(false);
        setFailure({ kind: 'click-again' });
      },
      (e) => {
        setAdding(false);
        setFailure(toPasskeyFailure(e));
      }
    );
  }

  function needsStepUp() {
    return (
      user?.needsSuperJwtToken &&
      tokenService.superPowersRemainingMs(tokenService.getToken()) <
        SUPER_TOKEN_MIN_REMAINING_MS
    );
  }

  function stepUpFirst() {
    setAdding(true);
    waitForSuperToken({
      onSuccess: () => {
        setAdding(false);
        setFailure({ kind: 'click-again' });
      },
      onCancel: () => setAdding(false),
    });
  }

  async function register({
    challengeId,
    options,
  }: PasskeyRegistrationOptions) {
    setAdding(true);
    let credential: Awaited<ReturnType<typeof createPasskeyCredential>>;
    try {
      credential = await createPasskeyCredential(options);
    } catch (e) {
      setAdding(false);
      setFailure(toPasskeyFailure(e));
      return;
    }
    registrationChallenge.discard();
    try {
      await registerLoadable.mutateAsync({
        content: {
          'application/json': { challengeId, credential, name: defaultName() },
        },
      });
      await Promise.all([passkeysLoadable.refetch(), refetchInitialData()]);
      messageService.success(
        <T keyName="passkey-added-success" defaultValue="Passkey added" />
      );
    } catch (e) {
      const code = (e as { code?: string } | undefined)?.code;
      if (code && code !== 'passkey_already_registered') {
        signalUnknownPasskey(options.rp.id, credential.id);
      }
      setFailure(toPasskeyFailure(e));
    } finally {
      registrationChallenge.refetch().catch(() => {});
      setAdding(false);
    }
  }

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
