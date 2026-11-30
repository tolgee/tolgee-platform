import { useEffect, useState } from 'react';
import { Dialog, DialogContent, DialogTitle, Typography } from '@mui/material';
import { T } from '@tolgee/react';

import { useConfig, useUser } from 'tg.globalContext/helpers';
import {
  useGlobalActions,
  useGlobalContext,
} from 'tg.globalContext/GlobalContext';
import { isWebAuthnSupported } from 'tg.component/security/passkeys/webauthn';
import { SensitiveOperationPasskeyPane } from 'tg.component/security/sensitiveOperation/SensitiveOperationPasskeyPane';
import { SensitiveOperationCodeForm } from 'tg.component/security/sensitiveOperation/SensitiveOperationCodeForm';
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
          <SensitiveOperationPasskeyPane
            mfaEnabled={mfaEnabled}
            superTokenMutation={superTokenMutation}
            onSuccess={superTokenRequestSuccess}
            onUseCode={showCodeForm}
            onCancel={superTokenRequestCancel}
          />
        ) : (
          <SensitiveOperationCodeForm
            mfaEnabled={mfaEnabled}
            superTokenMutation={superTokenMutation}
            onSuccess={superTokenRequestSuccess}
            onCancel={superTokenRequestCancel}
            onUsePasskey={passkeyUsable ? showPasskeyPane : undefined}
          />
        )}
      </DialogContent>
    </Dialog>
  );
};
