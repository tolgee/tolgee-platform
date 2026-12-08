import { useState } from 'react';
import { Box, Button, Typography, styled } from '@mui/material';
import { Plus } from '@untitled-ui/icons-react';
import { T } from '@tolgee/react';

import { useOrganization } from 'tg.views/organizations/useOrganization';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { confirmation } from 'tg.hooks/confirmation';
import { components } from 'tg.service/apiSchema.generated';

import { InstallAppDialog } from 'tg.views/organizations/apps/installedApps/InstallAppDialog';
import { RefreshAppDialog } from 'tg.views/organizations/apps/installedApps/RefreshAppDialog';
import { InstalledAppListItem } from 'tg.views/organizations/apps/installedApps/InstalledAppListItem';
import { INSTALLED_APPS_INVALIDATE_PREFIXES } from 'tg.views/organizations/apps/installedApps/installedAppsConstants';
import { AppsAlphaChip } from 'tg.component/apps/AppsAlphaBadge';
import { AppsLoadState } from 'tg.component/apps/AppsLoadState';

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

const StyledRow = styled('div')`
  border-top: 1px solid ${({ theme }) => theme.palette.divider};
  padding: ${({ theme }) => theme.spacing(1.75, 2.5)};
`;

export const InstalledAppsSection = () => {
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
    invalidatePrefix: [...INSTALLED_APPS_INVALIDATE_PREFIXES],
  });

  if (!organization) {
    return null;
  }

  const handleRemove = (installId: number, name: string) => {
    confirmation({
      title: (
        <T
          keyName="installed_apps_remove_confirm_title"
          defaultValue="Remove app?"
        />
      ),
      message: (
        <T
          keyName="installed_apps_remove_confirm_message"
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
      <StyledContainer data-cy="organization-installed-apps-section">
        <StyledHeader>
          <Box minWidth={0}>
            <Box display="flex" alignItems="center" gap={1}>
              <Typography variant="h6">
                <T
                  keyName="installed_apps_section_title"
                  defaultValue="Installed apps"
                />
              </Typography>
              <AppsAlphaChip />
            </Box>
            <Typography variant="body2" color="text.secondary">
              <T
                keyName="installed_apps_section_description"
                defaultValue="Apps installed for this organization. Enable them per project in the project settings."
              />
            </Typography>
          </Box>
          <Button
            data-cy="organization-installed-apps-install-button"
            variant="contained"
            color="primary"
            sx={{ flexShrink: 0, whiteSpace: 'nowrap' }}
            startIcon={<Plus width={19} height={19} />}
            onClick={() => setDialogOpen(true)}
          >
            <T
              keyName="installed_apps_install_button"
              defaultValue="Install app"
            />
          </Button>
        </StyledHeader>

        {(apps.isLoading || Boolean(apps.error)) && (
          <StyledRow>
            <AppsLoadState
              loading={apps.isLoading}
              error={Boolean(apps.error)}
              onRetry={() => apps.refetch()}
              errorMessage={
                <T
                  keyName="installed_apps_load_error"
                  defaultValue="Failed to load installed apps. Try again."
                />
              }
              retryLabel={
                <T keyName="installed_apps_retry" defaultValue="Retry" />
              }
              loadingDataCy="organization-installed-apps-loading"
              errorDataCy="organization-installed-apps-error"
              retryDataCy="organization-installed-apps-retry"
            />
          </StyledRow>
        )}

        {!apps.isLoading && !apps.error && items.length === 0 && (
          <StyledRow>
            <Typography
              variant="body2"
              color="text.secondary"
              data-cy="organization-installed-apps-empty"
            >
              <T
                keyName="installed_apps_empty"
                defaultValue="No apps are installed for this organization yet. Install one from its manifest URL with the Install app button."
              />
            </Typography>
          </StyledRow>
        )}

        {items.map((item) => (
          <InstalledAppListItem
            key={item.id}
            item={item}
            onRefresh={() => setRefreshing(item)}
            onRemove={() => handleRemove(item.id, item.name)}
            removeDisabled={removeMutation.isLoading}
          />
        ))}
      </StyledContainer>

      <InstallAppDialog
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
