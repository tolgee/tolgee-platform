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

export const SensitiveOperationAuthDialog = () => {
  const { superTokenRequestCancel, superTokenRequestSuccess } =
    useGlobalActions();
  const dialogOpen = useGlobalContext((c) => c.auth.superTokenNeeded);
  const user = useUser();
  const config = useConfig();
  const [codeMode, setCodeMode] = useState(false);

  const passkeyUsable = Boolean(
    config.passkeysEnabled && user?.hasPasskeys && isWebAuthnSupported()
  );
  const totpEnabled = Boolean(user?.totpEnabled);

  useEffect(() => {
    if (!dialogOpen) {
      setCodeMode(false);
    }
  }, [dialogOpen]);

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
            totpEnabled={totpEnabled}
            onSuccess={superTokenRequestSuccess}
            onUseCode={() => setCodeMode(true)}
            onCancel={superTokenRequestCancel}
          />
        ) : (
          <SensitiveOperationCodeForm
            mfaEnabled={Boolean(user?.mfaEnabled)}
            totpEnabled={totpEnabled}
            onSuccess={superTokenRequestSuccess}
            onCancel={superTokenRequestCancel}
            onUsePasskey={passkeyUsable ? () => setCodeMode(false) : undefined}
          />
        )}
      </DialogContent>
    </Dialog>
  );
};
