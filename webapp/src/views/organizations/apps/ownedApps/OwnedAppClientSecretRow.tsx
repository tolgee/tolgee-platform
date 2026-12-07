import { useState } from 'react';
import { Box, IconButton, Tooltip, Typography, styled } from '@mui/material';
import { RefreshCcw01, Trash01 } from '@untitled-ui/icons-react';
import { T, useTranslate } from '@tolgee/react';

import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { components } from 'tg.service/apiSchema.generated';
import { confirmation } from 'tg.hooks/confirmation';
import {
  getActiveSecrets,
  getLastExpiryIfOnlyExpiringRemain,
} from 'tg.views/organizations/apps/ownedApps/activeSecrets';
import {
  CredentialRow,
  StyledMono,
} from 'tg.views/organizations/apps/ownedApps/CredentialRow';
import { ClientSecretRotationDialog } from 'tg.views/organizations/apps/ownedApps/ClientSecretRotationDialog';
import { OWNED_APPS_PREFIX } from 'tg.views/organizations/apps/ownedApps/ownedAppsConstants';
import { useShortDateTimeFormatter } from 'tg.views/organizations/apps/ownedApps/useShortDateTimeFormatter';

type AppSecretModel = components['schemas']['AppSecretModel'];

const StyledSecretLine = styled('div')`
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: ${({ theme }) => theme.spacing(1.5)};
  min-height: 30px;
  & + & {
    border-top: 1px dashed ${({ theme }) => theme.palette.divider};
  }
`;

type Props = {
  organizationId: number;
  appId: number;
  appName: string;
};

export const OwnedAppClientSecretRow = ({
  organizationId,
  appId,
  appName,
}: Props) => {
  const { t } = useTranslate();
  const formatShort = useShortDateTimeFormatter();
  const [rotationOpen, setRotationOpen] = useState(false);

  const secretsLoadable = useApiQuery({
    url: '/v2/organizations/{organizationId}/owned-apps/{appId}/secrets',
    method: 'get',
    path: { organizationId, appId },
  });

  const revokeMutation = useApiMutation({
    url: '/v2/organizations/{organizationId}/owned-apps/{appId}/secrets/{secretId}',
    method: 'delete',
    invalidatePrefix: OWNED_APPS_PREFIX,
  });

  const activeSecrets = getActiveSecrets(
    secretsLoadable.data?._embedded?.appSecrets ?? [],
    Date.now()
  );

  const handleRevoke = (secret: AppSecretModel) => {
    const lastExpiry = getLastExpiryIfOnlyExpiringRemain(
      activeSecrets,
      secret.id
    );
    confirmation({
      title: (
        <T
          keyName="owned_app_secret_revoke_confirm_title"
          defaultValue="Revoke this secret?"
        />
      ),
      message: (
        <>
          <T
            keyName="owned_app_secret_revoke_confirm_message"
            defaultValue="{value} stops authenticating immediately. Anything still using it, such as an app instance that has not switched to the newer secret yet, loses access."
            params={{ value: secret.name }}
          />
          {lastExpiry !== undefined && (
            <Box mt={1} data-cy="owned-app-secret-revoke-only-expiring-warning">
              <T
                keyName="owned_app_secret_revoke_only_expiring_warning"
                defaultValue="Every remaining secret expires by {date}. Rotate again before then, or the app loses access."
                params={{ date: formatShort(lastExpiry) }}
              />
            </Box>
          )}
        </>
      ),
      onConfirm: () =>
        revokeMutation.mutate({
          path: { organizationId, appId, secretId: secret.id },
          query: { force: false },
        }),
    });
  };

  return (
    <CredentialRow
      dataCy="owned-app-credential-client-secret"
      title={
        <T
          keyName="owned_app_secrets_list_title"
          defaultValue="Client secret"
        />
      }
      description={
        <T
          keyName="owned_app_secrets_short"
          defaultValue="How the app proves who it is. Rotate it if it may have leaked."
        />
      }
      actions={
        <Tooltip title={t('owned_app_secrets_rotate_button', 'Rotate')}>
          <IconButton
            size="small"
            color="primary"
            data-cy="owned-app-secrets-rotate"
            onClick={() => setRotationOpen(true)}
          >
            <RefreshCcw01 />
          </IconButton>
        </Tooltip>
      }
    >
      {activeSecrets.map((secret) => (
        <StyledSecretLine
          key={secret.id}
          data-cy="owned-app-secrets-item"
          data-cy-prefix={secret.name}
          data-cy-expiring={secret.expiresAt ? 'true' : 'false'}
        >
          <StyledMono data-cy="owned-app-secrets-item-value">
            {secret.name}
          </StyledMono>
          <Box display="flex" alignItems="center" gap={1}>
            {secret.expiresAt ? (
              <Typography variant="caption" color="warning.main" noWrap>
                <T
                  keyName="owned_app_secret_expires"
                  defaultValue="Expires {date}"
                  params={{ date: formatShort(secret.expiresAt) }}
                />
              </Typography>
            ) : (
              <Typography variant="caption" color="text.secondary" noWrap>
                {secret.lastUsedAt ? (
                  <T
                    keyName="owned_app_secret_last_used"
                    defaultValue="Last used {date}"
                    params={{ date: formatShort(secret.lastUsedAt) }}
                  />
                ) : (
                  <T
                    keyName="owned_app_secret_never_used"
                    defaultValue="Never used"
                  />
                )}
              </Typography>
            )}
            {activeSecrets.length > 1 && (
              <Tooltip title={t('owned_app_secret_revoke_button', 'Revoke')}>
                <IconButton
                  data-cy="owned-app-secret-revoke"
                  disabled={revokeMutation.isLoading}
                  onClick={() => handleRevoke(secret)}
                >
                  <Trash01 />
                </IconButton>
              </Tooltip>
            )}
          </Box>
        </StyledSecretLine>
      ))}

      {rotationOpen && (
        <ClientSecretRotationDialog
          organizationId={organizationId}
          appId={appId}
          appName={appName}
          onClose={() => setRotationOpen(false)}
        />
      )}
    </CredentialRow>
  );
};
