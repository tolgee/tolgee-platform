import { useState } from 'react';
import { Box, styled, Tooltip, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { useIsEmailVerified, useUser } from 'tg.globalContext/helpers';
import { useGlobalActions } from 'tg.globalContext/GlobalContext';
import { messageService } from 'tg.service/MessageService';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { BoxLoading } from 'tg.component/common/BoxLoading';
import {
  createPasskeyCredential,
  isWebAuthnSupported,
} from 'tg.component/security/passkeys/webauthn';
import {
  PasskeyFailureMessage,
  toPasskeyFailure,
} from 'tg.component/security/passkeys/PasskeyFailureMessage';

import { usePrefetchedChallenge } from 'tg.component/security/passkeys/usePrefetchedChallenge';
import { MfaRecoveryCodesDialog } from 'tg.views/userSettings/accountSecurity/MfaRecoveryCodesDialog';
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

export const PasskeysSettings = () => {
  const user = useUser();
  const isEmailVerified = useIsEmailVerified();
  const { handleAfterLogin } = useGlobalActions();
  const { t } = useTranslate();
  const [adding, setAdding] = useState(false);
  const [recoveryCodes, setRecoveryCodes] = useState<string[]>();
  const [renaming, setRenaming] = useState<{
    passkey: PasskeyModel;
    isNew: boolean;
  }>();
  const [addedPasskey, setAddedPasskey] = useState<PasskeyModel>();
  const supported = isWebAuthnSupported();

  const passkeysLoadable = useApiQuery({
    url: '/v2/user/passkeys',
    method: 'get',
  });

  const registrationOptionsLoadable = useApiMutation({
    url: '/v2/user/passkeys/registration-options',
    method: 'post',
  });

  const prefetchOptionsLoadable = useApiMutation({
    url: '/v2/user/passkeys/registration-options',
    method: 'post',
    fetchOptions: {
      disableAutoErrorHandle: true,
      disableSuperTokenPrompt: true,
    },
  });

  const registrationChallenge = usePrefetchedChallenge(
    () => prefetchOptionsLoadable.mutateAsync({}),
    supported && isEmailVerified
  );

  const registerLoadable = useApiMutation({
    url: '/v2/user/passkeys',
    method: 'post',
  });

  const passkeys = passkeysLoadable.data?._embedded?.passkeys ?? [];

  function addPasskey() {
    const prefetched = registrationChallenge.fresh();
    if (prefetched) {
      register(prefetched, true);
      return;
    }
    setAdding(true);
    registrationOptionsLoadable
      .mutateAsync({})
      .then((fetched) => register(fetched, false), onAddFailed);
  }

  async function register(
    { challengeId, options }: PasskeyRegistrationOptions,
    wasPrefetched: boolean
  ) {
    setAdding(true);
    let submitted = false;
    try {
      const credential = await createPasskeyCredential(options);
      submitted = true;
      const result = await registerLoadable.mutateAsync({
        content: { 'application/json': { challengeId, credential } },
      });
      await handleAfterLogin({ accessToken: result.accessToken });
      passkeysLoadable.refetch();
      messageService.success(
        <T keyName="passkey-added-success" defaultValue="Passkey added" />
      );
      if (result.recoveryCodes) {
        setAddedPasskey(result.passkey);
        setRecoveryCodes(result.recoveryCodes);
      } else {
        setRenaming({ passkey: result.passkey, isNew: true });
      }
    } catch (e) {
      onAddFailed(e);
    } finally {
      if (submitted || !wasPrefetched) {
        registrationChallenge.refetch().catch(() => {});
      }
      setAdding(false);
    }
  }

  function onAddFailed(e: unknown) {
    setAdding(false);
    const failure = toPasskeyFailure(e);
    if (failure && failure.kind !== 'api') {
      messageService.error(<PasskeyFailureMessage failure={failure} />);
    }
  }

  if (!user) return null;

  const addButton = (
    <LoadingButton
      variant={passkeys.length ? 'outlined' : 'contained'}
      color="primary"
      loading={adding}
      disabled={!supported}
      onClick={addPasskey}
      data-cy="passkey-add-button"
    >
      <T keyName="passkey-add-button" defaultValue="Add passkey" />
    </LoadingButton>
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
            defaultValue="Sign in and confirm sensitive actions with your fingerprint, face or device screen lock instead of a code."
          />
        </Typography>
        {isEmailVerified && (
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
        )}
      </Box>

      {passkeysLoadable.isLoading ? (
        <BoxLoading />
      ) : (
        passkeys.length > 0 && (
          <StyledList data-cy="passkeys-list">
            {passkeys.map((passkey) => (
              <PasskeyItem
                key={passkey.id}
                passkey={passkey}
                isLastMfaMethod={passkeys.length === 1 && !user.totpEnabled}
                onRename={() => setRenaming({ passkey, isNew: false })}
                onDeleted={() => passkeysLoadable.refetch()}
              />
            ))}
          </StyledList>
        )
      )}

      {renaming && (
        <PasskeyRenameDialog
          passkey={renaming.passkey}
          isNew={renaming.isNew}
          onClose={() => setRenaming(undefined)}
        />
      )}
      {recoveryCodes && (
        <MfaRecoveryCodesDialog
          codes={recoveryCodes}
          onClose={() => {
            setRecoveryCodes(undefined);
            if (addedPasskey) {
              setRenaming({ passkey: addedPasskey, isNew: true });
              setAddedPasskey(undefined);
            }
          }}
        />
      )}
    </Box>
  );
};
