import { useState } from 'react';
import { Box, IconButton, Tooltip } from '@mui/material';
import { Eye, EyeOff, RefreshCcw01 } from '@untitled-ui/icons-react';
import { T, useTranslate } from '@tolgee/react';

import { useApiQuery } from 'tg.service/http/useQueryApi';
import { ClipboardCopy } from 'tg.component/common/ClipboardCopy';
import {
  CredentialRow,
  StyledEllipsisMono,
  StyledMono,
} from 'tg.views/organizations/apps/ownedApps/CredentialRow';
import { WebhookSecretRotationDialog } from 'tg.views/organizations/apps/ownedApps/WebhookSecretRotationDialog';

type Props = {
  organizationId: number;
  appId: number;
  appName: string;
};

export const OwnedAppWebhookSecretRow = ({
  organizationId,
  appId,
  appName,
}: Props) => {
  const { t } = useTranslate();
  const [revealed, setRevealed] = useState(false);
  const [rotationOpen, setRotationOpen] = useState(false);

  const secretLoadable = useApiQuery({
    url: '/v2/organizations/{organizationId}/owned-apps/{appId}/webhook-secret',
    method: 'get',
    path: { organizationId, appId },
    options: { enabled: revealed },
  });

  return (
    <CredentialRow
      dataCy="owned-app-credential-webhook-secret"
      title={
        <T
          keyName="owned_app_webhook_secret_title"
          defaultValue="Webhook signing secret"
        />
      }
      description={
        <T
          keyName="owned_app_webhook_secret_short"
          defaultValue="Lets the app verify a lifecycle delivery really came from Tolgee."
        />
      }
      actions={
        <>
          <Tooltip
            title={
              revealed
                ? t('owned_app_webhook_secret_hide', 'Hide')
                : t('owned_app_webhook_secret_reveal', 'Reveal')
            }
          >
            <IconButton
              data-cy="owned-app-webhook-secret-reveal"
              onClick={() => setRevealed((v) => !v)}
            >
              {revealed ? <EyeOff /> : <Eye />}
            </IconButton>
          </Tooltip>
          <Tooltip
            title={t('owned_app_webhook_secret_rotate_button', 'Rotate')}
          >
            <IconButton
              color="primary"
              data-cy="owned-app-webhook-secret-rotate"
              onClick={() => setRotationOpen(true)}
            >
              <RefreshCcw01 />
            </IconButton>
          </Tooltip>
        </>
      }
    >
      <Box data-cy="owned-app-webhook-secret-row" minWidth={0}>
        {revealed && secretLoadable.data ? (
          <Box display="flex" alignItems="center" gap={0.5} minWidth={0}>
            <StyledEllipsisMono
              data-cy="owned-app-webhook-secret-value"
              data-sentry-mask=""
            >
              {secretLoadable.data.secret}
            </StyledEllipsisMono>
            <Box data-cy="owned-app-webhook-secret-copy">
              <ClipboardCopy value={() => secretLoadable.data?.secret ?? ''} />
            </Box>
          </Box>
        ) : (
          <StyledMono>••••••••••••••••••••</StyledMono>
        )}
      </Box>

      {rotationOpen && (
        <WebhookSecretRotationDialog
          organizationId={organizationId}
          appId={appId}
          appName={appName}
          onClose={() => setRotationOpen(false)}
        />
      )}
    </CredentialRow>
  );
};
