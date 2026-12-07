import { useState } from 'react';
import {
  Box,
  Button,
  IconButton,
  Tooltip,
  Typography,
  styled,
} from '@mui/material';
import { RefreshCcw01, Trash01 } from '@untitled-ui/icons-react';
import { T } from '@tolgee/react';

import { useOrganization } from 'tg.views/organizations/useOrganization';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { confirmation } from 'tg.hooks/confirmation';
import { components } from 'tg.service/apiSchema.generated';

import { RegisterAppDialog } from 'tg.views/organizations/apps/registeredApps/RegisterAppDialog';
import { RefreshAppDialog } from 'tg.views/organizations/apps/registeredApps/RefreshAppDialog';
import { AppSummary } from 'tg.component/apps/AppSummary';
import { AppChips } from 'tg.component/apps/AppChips';
import { AppScopeChips } from 'tg.component/apps/AppScopeChips';
import { AppIcon } from 'tg.component/apps/AppIcon';
import { AppsAlphaChip } from 'tg.component/apps/AppsAlphaBadge';

type AppInstallModel = components['schemas']['AppInstallModel'];

const StyledContainer = styled('div')`
  display: grid;
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  border: 1px solid ${({ theme }) => theme.palette.divider};
  background: ${({ theme }) => theme.palette.background.paper};
`;

const StyledHeader = styled('div')`
  padding: ${({ theme }) => theme.spacing(2.5)};
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: ${({ theme }) => theme.spacing(2)};
`;

const StyledItem = styled('div')`
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-top: 1px solid ${({ theme }) => theme.palette.divider};
  padding: ${({ theme }) => theme.spacing(1.75, 2.5)};
  gap: ${({ theme }) => theme.spacing(2)};
`;

const StyledItemMeta = styled('div')`
  display: grid;
  gap: ${({ theme }) => theme.spacing(0.75)};
  min-width: 0;
`;

export const RegisteredAppsSection = () => {
  const organization = useOrganization();
  const [dialogOpen, setDialogOpen] = useState(false);
  const [refreshing, setRefreshing] = useState<AppInstallModel | null>(null);

  const apps = useApiQuery({
    url: '/v2/organizations/{organizationId}/apps',
    method: 'get',
    path: {
      organizationId: organization?.id ?? 0,
    },
    options: {
      enabled: Boolean(organization),
    },
  });

  const removeMutation = useApiMutation({
    url: '/v2/organizations/{organizationId}/apps/{installId}',
    method: 'delete',
    invalidatePrefix: [
      '/v2/organizations/{organizationId}/apps',
      '/v2/projects/{projectId}/apps',
    ],
  });

  if (!organization) {
    return null;
  }

  const handleRemove = (installId: number, name: string) => {
    confirmation({
      title: (
        <T
          keyName="registered_apps_remove_confirm_title"
          defaultValue="Remove app?"
        />
      ),
      message: (
        <T
          keyName="registered_apps_remove_confirm_message"
          defaultValue="Remove {name} from this organization? It will be disabled in every project it was enabled for."
          params={{ name }}
        />
      ),
      onConfirm: () => {
        removeMutation.mutate({
          path: { organizationId: organization.id, installId },
        });
      },
    });
  };

  const items = apps.data?._embedded?.appInstalls ?? [];

  return (
    <>
      <StyledContainer data-cy="registered-apps-section">
        <StyledHeader>
          <Box minWidth={0}>
            <Box display="flex" alignItems="center" gap={1}>
              <Typography variant="h6">
                <T
                  keyName="registered_apps_section_title"
                  defaultValue="Installed apps"
                />
              </Typography>
              <AppsAlphaChip />
            </Box>
            <Typography variant="body2" color="text.secondary">
              <T
                keyName="registered_apps_section_description"
                defaultValue="Apps installed for this organization. Enable them per project in the project settings."
              />
            </Typography>
          </Box>
          <Button
            data-cy="registered-apps-install-button"
            variant="contained"
            color="primary"
            onClick={() => setDialogOpen(true)}
          >
            <T
              keyName="registered_apps_install_button"
              defaultValue="Install app"
            />
          </Button>
        </StyledHeader>

        {!apps.isLoading && !apps.error && items.length === 0 && (
          <StyledItem>
            <Typography
              variant="body2"
              color="text.secondary"
              data-cy="registered-apps-empty"
            >
              <T
                keyName="registered_apps_empty"
                defaultValue="No apps are installed for this organization yet. Install one from its manifest URL with the Install app button."
              />
            </Typography>
          </StyledItem>
        )}

        {items.map((item) => {
          const dashboardPages = item.modules?.['project-dashboard-page'] ?? [];
          return (
            <StyledItem
              key={item.id}
              data-cy="registered-apps-item"
              data-cy-app-id={item.appId}
            >
              <StyledItemMeta>
                <AppSummary
                  name={item.name}
                  version={item.version}
                  url={item.manifestUrl}
                  icon={item.icon}
                  appId={item.appId}
                />
                <AppChips
                  items={dashboardPages.map((module) => ({
                    id: module.key,
                    label: (
                      <>
                        <AppIcon icon={module.icon} size={14} />
                        {module.title}
                      </>
                    ),
                  }))}
                  dataCy="registered-apps-item-modules"
                  label={
                    <T
                      keyName="registered_apps_pages_chips_label"
                      defaultValue="Pages"
                    />
                  }
                  tooltip={
                    <T
                      keyName="registered_apps_pages_chips_tooltip"
                      defaultValue="Pages this app adds to the project menu of every project it is enabled for."
                    />
                  }
                  emptyLabel={
                    <T
                      keyName="registered_apps_pages_chips_empty"
                      defaultValue="Adds no pages"
                    />
                  }
                />
                <AppScopeChips
                  scopes={item.scopes}
                  variant="outlined"
                  dataCy="registered-apps-item-scopes"
                  label={
                    <T
                      keyName="registered_apps_scopes_chips_label"
                      defaultValue="Permissions"
                    />
                  }
                  tooltip={
                    <T
                      keyName="registered_apps_scopes_chips_tooltip"
                      defaultValue="Permissions the app was granted when it was installed. They apply in every project the app is enabled for."
                    />
                  }
                  emptyLabel={
                    <T
                      keyName="registered_apps_scopes_chips_empty"
                      defaultValue="No permissions granted"
                    />
                  }
                />
                {item.pendingScopes.length > 0 && (
                  <AppScopeChips
                    scopes={item.pendingScopes}
                    color="warning"
                    dataCy="registered-apps-item-pending-scopes"
                    label={
                      <T
                        keyName="registered_apps_pending_scopes_chips_label"
                        defaultValue="Requested, not granted"
                      />
                    }
                    tooltip={
                      <T
                        keyName="registered_apps_pending_scopes_chips_tooltip"
                        defaultValue="The app's manifest now requests these permissions. Refresh the app to review and approve them."
                      />
                    }
                  />
                )}
              </StyledItemMeta>
              <Box display="flex" gap={1}>
                <Tooltip
                  title={
                    <T
                      keyName="registered_apps_refresh_tooltip"
                      defaultValue="Refresh manifest"
                    />
                  }
                >
                  <IconButton
                    data-cy="registered-apps-item-refresh"
                    onClick={() => setRefreshing(item)}
                  >
                    <RefreshCcw01 />
                  </IconButton>
                </Tooltip>
                <Tooltip
                  title={
                    <T
                      keyName="registered_apps_remove_tooltip"
                      defaultValue="Remove app"
                    />
                  }
                >
                  <IconButton
                    data-cy="registered-apps-item-remove"
                    onClick={() => handleRemove(item.id, item.name)}
                    disabled={removeMutation.isLoading}
                  >
                    <Trash01 />
                  </IconButton>
                </Tooltip>
              </Box>
            </StyledItem>
          );
        })}
      </StyledContainer>

      <RegisterAppDialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
      />

      {refreshing && (
        <RefreshAppDialog
          organizationId={organization.id}
          install={refreshing}
          onClose={() => setRefreshing(null)}
        />
      )}
    </>
  );
};
