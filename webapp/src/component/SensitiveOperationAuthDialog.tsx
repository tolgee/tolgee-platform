import { useEffect, useRef, useState } from 'react';
import { Dialog, DialogContent, DialogTitle, Typography } from '@mui/material';
import { T } from '@tolgee/react';

import { useConfig, useUser } from 'tg.globalContext/helpers';
import {
  useGlobalActions,
  useGlobalContext,
} from 'tg.globalContext/GlobalContext';
import { isRecoveryCode } from 'tg.globalContext/useAuthService';
import { isWebAuthnSupported } from 'tg.component/security/passkeys/webauthn';
import { ConfirmIdentityPasskeyPane } from 'tg.component/security/sensitiveOperation/ConfirmIdentityPasskeyPane';
import { ConfirmIdentityForm } from 'tg.component/security/sensitiveOperation/ConfirmIdentityForm';
import { useSuperTokenMutation } from 'tg.component/security/sensitiveOperation/useSuperTokenMutation';
import { useLoadingRegister } from 'tg.component/GlobalLoading';

export const SensitiveOperationAuthDialog = () => {
  const { superTokenRequestCancel, superTokenRequestSuccess } =
    useGlobalActions();
  const dialogOpen = useGlobalContext((c) => c.auth.superTokenNeeded);
  const user = useUser();
  const config = useConfig();
  const [codeMode, setCodeMode] = useState(false);
  const superTokenMutation = useSuperTokenMutation();
  const cancelCountRef = useRef(0);

  // the requests waiting for the super token in the background should not show the loading indicator
  useLoadingRegister(dialogOpen && !superTokenMutation.isLoading);

  const passkeyUsable = Boolean(
    config.passkeysEnabled && user?.hasPasskeys && isWebAuthnSupported()
  );
  const mfaEnabled = Boolean(user?.mfaEnabled);

  useEffect(() => {
    if (!dialogOpen) {
      superTokenMutation.reset();
      setCodeMode(false);
    }
  }, [dialogOpen]);

  function showCodeForm() {
    superTokenMutation.reset();
    setCodeMode(true);
  }

  function cancel() {
    cancelCountRef.current++;
    superTokenRequestCancel();
  }

  function showPasskeyPane() {
    superTokenMutation.reset();
    setCodeMode(false);
  }

  return (
    <Dialog open={dialogOpen} data-cy="sensitive-protection-dialog">
      <DialogTitle>
        <T keyName="sensitive-authentication-dialog-title" />
      </DialogTitle>
      <DialogContent>
        <Typography variant="body2">
          <T keyName="sensitive-authentication-message" />
        </Typography>
        {passkeyUsable && !codeMode ? (
          <ConfirmIdentityPasskeyPane
            submit={async (passkey) => {
              const cancelCount = cancelCountRef.current;
              const response = await superTokenMutation.mutateAsync({
                content: { 'application/json': { passkey } },
              });
              if (cancelCount !== cancelCountRef.current) return;
              superTokenRequestSuccess(response.accessToken!);
            }}
            fallbackLabel={
              mfaEnabled ? (
                <T
                  keyName="sensitive-dialog-use-2fa-code-instead"
                  defaultValue="Use a 2FA code instead"
                />
              ) : (
                <T
                  keyName="sensitive-dialog-use-password-instead"
                  defaultValue="Use your password instead"
                />
              )
            }
            onUseFallback={showCodeForm}
            onCancel={cancel}
          />
        ) : (
          <ConfirmIdentityForm
            askPassword={!mfaEnabled}
            askOtp={mfaEnabled}
            intro={
              mfaEnabled && (
                <Typography variant="body2">
                  <T keyName="sensitive-dialog-provide-2fa-code" />
                </Typography>
              )
            }
            submitLabel={<T keyName="sensitive-auth-submit-button" />}
            saveActionLoadable={superTokenMutation}
            onSubmit={(values) => {
              const cancelCount = cancelCountRef.current;
              superTokenMutation.mutate(
                { content: { 'application/json': values } },
                {
                  onSuccess(res) {
                    if (cancelCount !== cancelCountRef.current) return;
                    superTokenRequestSuccess(res.accessToken!, {
                      confirmedWithoutPasskey: true,
                      recoveryCodeUsed: isRecoveryCode(values.otp),
                    });
                  },
                }
              );
            }}
            onCancel={cancel}
            onUsePasskey={passkeyUsable ? showPasskeyPane : undefined}
          />
        )}
      </DialogContent>
    </Dialog>
  );
};
