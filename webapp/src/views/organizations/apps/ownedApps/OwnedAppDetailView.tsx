import { Box, Divider, Typography, styled } from '@mui/material';
import { Redirect, useHistory, useParams } from 'react-router-dom';
import { T, useTranslate } from '@tolgee/react';

import { BaseOrganizationSettingsView } from 'tg.views/organizations/components/BaseOrganizationSettingsView';
import { useOrganization } from 'tg.views/organizations/useOrganization';
import { LINKS, PARAMS } from 'tg.constants/links';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { confirmation } from 'tg.hooks/confirmation';
import { messageService } from 'tg.service/MessageService';
import { ClipboardCopy } from 'tg.component/common/ClipboardCopy';
import { DangerButton } from 'tg.component/DangerZone/DangerButton';
import { DangerZone } from 'tg.component/DangerZone/DangerZone';
import { AppAvatar } from 'tg.component/apps/AppAvatar';
import { AppField } from 'tg.component/apps/AppField';
import { AppManifestFailureDetails } from 'tg.views/organizations/apps/ownedApps/AppManifestFailureDetails';
import {
  CredentialRow,
  StyledMetaLine,
  StyledMono,
} from 'tg.views/organizations/apps/ownedApps/CredentialRow';
import { isManifestHealthy } from 'tg.views/organizations/apps/ownedApps/manifestHealth';
import { OwnedAppClientSecretRow } from 'tg.views/organizations/apps/ownedApps/OwnedAppClientSecretRow';
import { OwnedAppHealthChip } from 'tg.views/organizations/apps/ownedApps/OwnedAppHealthChip';
import { OwnedAppWebhookSecretRow } from 'tg.views/organizations/apps/ownedApps/OwnedAppWebhookSecretRow';
import { OWNED_APPS_PREFIX } from 'tg.views/organizations/apps/ownedApps/ownedAppsConstants';
import { useShortDateTimeFormatter } from 'tg.views/organizations/apps/ownedApps/useShortDateTimeFormatter';

const StyledFieldGrid = styled('div')`
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
  gap: ${({ theme }) => theme.spacing(1.25, 3)};
`;

export const OwnedAppDetailView = () => {
  const organization = useOrganization();
  const { t } = useTranslate();
  const history = useHistory();
  const params = useParams<Record<string, string>>();
  const appId = Number(params[PARAMS.APP_ID]);
  const organizationId = organization?.id ?? 0;

  const formatShort = useShortDateTimeFormatter();

  const appLoadable = useApiQuery({
    url: '/v2/organizations/{organizationId}/owned-apps/{appId}',
    method: 'get',
    path: { organizationId, appId },
    options: { enabled: Boolean(organization) && Number.isFinite(appId) },
  });

  const removeMutation = useApiMutation({
    url: '/v2/organizations/{organizationId}/owned-apps/{appId}',
    method: 'delete',
    invalidatePrefix: [
      '/v2/organizations/{organizationId}/apps',
      OWNED_APPS_PREFIX,
    ],
  });

  const app = appLoadable.data;

  const ownedListLink = organization
    ? LINKS.ORGANIZATION_APPS_OWNED.build({
        [PARAMS.ORGANIZATION_SLUG]: organization.slug,
      })
    : '';

  if ((!Number.isFinite(appId) || appLoadable.error) && ownedListLink) {
    return <Redirect to={ownedListLink} />;
  }

  const handleRemoveEverywhere = () => {
    if (!app) return;
    confirmation({
      title: (
        <T
          keyName="owned_apps_remove_confirm_title"
          defaultValue="Remove this app everywhere?"
        />
      ),
      message: (
        <T
          keyName="owned_apps_remove_confirm_message"
          defaultValue="{name} is uninstalled from every organization that installed it, this one included ({count, plural, one {# organization} other {# organizations}} right now). Its app-level credentials stop working immediately, and every project it is enabled in loses it. This cannot be undone."
          params={{ name: app.name, count: app.installCount }}
        />
      ),
      confirmButtonText: (
        <T
          keyName="owned_apps_remove_confirm_button"
          defaultValue="Remove everywhere"
        />
      ),
      hardModeText: app.name.toUpperCase(),
      onConfirm: () =>
        removeMutation.mutate(
          { path: { organizationId, appId } },
          {
            onSuccess() {
              history.push(ownedListLink);
              messageService.success(
                <T
                  keyName="owned_app_removed_message"
                  defaultValue="App removed"
                />
              );
            },
          }
        ),
    });
  };

  return (
    <BaseOrganizationSettingsView
      windowTitle={app?.name ?? t('organization_apps_title')}
      link={LINKS.ORGANIZATION_APPS_OWNED}
      title={app?.name ?? t('organization_apps_title')}
      navigation={
        organization
          ? [
              [t('organization_apps_title'), ownedListLink],
              [
                app?.name ?? '',
                LINKS.ORGANIZATION_APP.build({
                  [PARAMS.ORGANIZATION_SLUG]: organization.slug,
                  [PARAMS.APP_ID]: appId,
                }),
              ],
            ]
          : []
      }
      hideChildrenOnLoading={false}
      maxWidth="normal"
    >
      {app && (
        <Box display="grid" gap={1.5} data-cy="owned-app-detail">
          <Box display="flex" alignItems="center" gap={2}>
            <AppAvatar
              icon={app.icon}
              name={app.name}
              appId={app.appId}
              size={56}
            />
            <Box flex={1} minWidth={0} display="grid" gap={0.25}>
              <Box
                display="flex"
                alignItems="center"
                gap={1.25}
                flexWrap="wrap"
              >
                <Typography variant="h6">{app.name}</Typography>
                {app.version && (
                  <Typography variant="body2" color="text.secondary">
                    v{app.version}
                  </Typography>
                )}
                <OwnedAppHealthChip app={app} />
              </Box>
              <StyledMetaLine>
                <span>
                  <T
                    keyName="owned_apps_install_count"
                    defaultValue="Installed by {count, plural, one {# organization} other {# organizations}}"
                    params={{ count: app.installCount }}
                  />
                </span>
                {app.manifestLastCheckedAt != null && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span>
                      <T
                        keyName="owned_app_health_last_checked"
                        defaultValue="Manifest last checked {date}"
                        params={{
                          date: formatShort(app.manifestLastCheckedAt),
                        }}
                      />
                    </span>
                  </>
                )}
              </StyledMetaLine>
            </Box>
          </Box>

          {!isManifestHealthy(app) && <AppManifestFailureDetails app={app} />}

          <Divider sx={{ my: 1 }} />

          <StyledFieldGrid>
            <AppField
              label={
                <T keyName="owned_app_field_app_id" defaultValue="App id" />
              }
            >
              <StyledMono data-cy="owned-app-detail-app-id">
                {app.appId}
              </StyledMono>
            </AppField>
            <AppField
              label={
                <T keyName="owned_app_field_base_url" defaultValue="Base URL" />
              }
            >
              <StyledMono>{app.baseUrl}</StyledMono>
            </AppField>
            <Box gridColumn="1 / -1">
              <AppField
                label={
                  <T
                    keyName="owned_app_field_manifest_url"
                    defaultValue="Manifest URL"
                  />
                }
              >
                <StyledMono>{app.manifestUrl}</StyledMono>
              </AppField>
            </Box>
          </StyledFieldGrid>

          <Divider sx={{ my: 1 }} />

          <Box data-cy="owned-app-security-section">
            <Typography variant="h5" mb={0.5}>
              <T keyName="owned_app_security_title" defaultValue="Security" />
            </Typography>

            {app.clientId && (
              <CredentialRow
                dataCy="owned-app-credential-client-id"
                title={
                  <T
                    keyName="owned_app_secrets_client_id_label"
                    defaultValue="Client ID"
                  />
                }
                description={
                  <T
                    keyName="owned_app_client_id_short"
                    defaultValue="Public identifier. Safe to share."
                  />
                }
              >
                <Box display="flex" alignItems="center" gap={0.5} minWidth={0}>
                  <StyledMono data-cy="owned-app-secrets-client-id">
                    {app.clientId}
                  </StyledMono>
                  <Box data-cy="owned-app-client-id-copy">
                    <ClipboardCopy value={() => app.clientId ?? ''} />
                  </Box>
                </Box>
              </CredentialRow>
            )}

            <OwnedAppClientSecretRow
              organizationId={organizationId}
              appId={appId}
              appName={app.name}
            />

            <OwnedAppWebhookSecretRow
              organizationId={organizationId}
              appId={appId}
              appName={app.name}
            />
          </Box>

          <Box mt={2} mb={1}>
            <Typography variant="h5">
              <T
                keyName="project_settings_danger_zone_title"
                defaultValue="Danger zone"
              />
            </Typography>
          </Box>
          <DangerZone
            actions={[
              {
                description: (
                  <T
                    keyName="owned_app_remove_app_description"
                    defaultValue="Removes the app from every organization that installed it and revokes its credentials. Projects using it lose it immediately. This cannot be undone."
                  />
                ),
                button: (
                  <DangerButton
                    data-cy="owned-app-remove-everywhere"
                    loading={removeMutation.isLoading}
                    onClick={handleRemoveEverywhere}
                  >
                    <T
                      keyName="owned_app_remove_app_button"
                      defaultValue="Remove app"
                    />
                  </DangerButton>
                ),
              },
            ]}
          />
        </Box>
      )}
    </BaseOrganizationSettingsView>
  );
};
