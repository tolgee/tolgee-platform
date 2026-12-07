import React, { useEffect, useState } from 'react';
import {
  Box,
  Button,
  CircularProgress,
  DialogActions,
  DialogContent,
  Typography,
} from '@mui/material';
import { T } from '@tolgee/react';

import LoadingButton from 'tg.component/common/form/LoadingButton';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import { components } from 'tg.service/apiSchema.generated';

import { AppRegisterDialogShell } from 'tg.component/apps/AppRegisterDialogShell';
import { AppSummary } from 'tg.component/apps/AppSummary';
import { AppScopeChips } from 'tg.component/apps/AppScopeChips';
import { AppRegisterError } from 'tg.component/apps/AppRegisterError';
import { INSTALLED_APPS_INVALIDATE_PREFIXES } from 'tg.views/organizations/apps/installedApps/installedAppsConstants';
import { diffScopes } from 'tg.views/organizations/apps/installedApps/diffScopes';

type AppInstallModel = components['schemas']['AppInstallModel'];
type AppManifestPreviewModel = components['schemas']['AppManifestPreviewModel'];

type Props = {
  organizationId: number;
  install: AppInstallModel;
  onClose: () => void;
};

export const RefreshAppDialog = ({
  organizationId,
  install,
  onClose,
}: Props) => {
  const [preview, setPreview] = useState<AppManifestPreviewModel | null>(null);

  const previewMutation = useApiMutation({
    url: '/v2/organizations/{organizationId}/apps/preview',
    method: 'post',
    fetchOptions: { disableAutoErrorHandle: true },
  });

  const refreshMutation = useApiMutation({
    url: '/v2/organizations/{organizationId}/apps/{installId}/refresh',
    method: 'post',
    invalidatePrefix: [...INSTALLED_APPS_INVALIDATE_PREFIXES],
  });

  useEffect(() => {
    previewMutation.mutate(
      {
        path: { organizationId },
        content: {
          'application/json': {
            manifestUrl: install.manifestUrl,
            install: true,
          },
        },
      },
      {
        onSuccess: (data) => setPreview(data),
      }
    );
  }, []);

  const handleConfirm = () => {
    refreshMutation.mutate(
      { path: { organizationId, installId: install.id } },
      { onSuccess: onClose }
    );
  };

  const { added, kept, removed } = diffScopes(
    install.scopes,
    preview?.requestedScopes ?? []
  );

  return (
    <AppRegisterDialogShell
      open
      onClose={onClose}
      disableDismiss={refreshMutation.isLoading}
      dataCy="app-refresh-dialog"
      title={
        <T keyName="app_refresh_dialog_title" defaultValue="Refresh app" />
      }
    >
      <DialogContent data-cy="app-refresh-content">
        {previewMutation.isLoading && (
          <Box display="flex" justifyContent="center" py={4}>
            <CircularProgress size={24} />
          </Box>
        )}

        <AppRegisterError
          error={previewMutation.error}
          dataCy="app-register-error"
        />

        {preview && (
          <>
            <Box mb={2}>
              <AppSummary
                name={preview.name}
                version={preview.version}
                url={preview.baseUrl}
                icon={preview.icon}
                appId={preview.appId}
              />
            </Box>

            <ScopeGroup
              scopes={added}
              dataCy="app-refresh-scope-added"
              chipProps={{ color: 'warning' }}
              heading={
                <T
                  keyName="app_refresh_added_scopes"
                  defaultValue="New permissions requested:"
                />
              }
            />

            <ScopeGroup
              scopes={removed}
              dataCy="app-refresh-scope-removed"
              chipProps={{ variant: 'outlined' }}
              heading={
                <T
                  keyName="app_refresh_removed_scopes"
                  defaultValue="Permissions no longer requested:"
                />
              }
            />

            <ScopeGroup
              scopes={kept}
              dataCy="app-refresh-scope-kept"
              heading={
                <T
                  keyName="app_refresh_kept_scopes"
                  defaultValue="Permissions already granted:"
                />
              }
            />

            {added.length === 0 &&
              kept.length === 0 &&
              removed.length === 0 && (
                <Typography variant="body2" color="text.secondary">
                  <T
                    keyName="app_refresh_no_scopes"
                    defaultValue="This app does not request any permissions."
                  />
                </Typography>
              )}
          </>
        )}
      </DialogContent>
      <DialogActions>
        <Button
          data-cy="app-refresh-cancel"
          onClick={onClose}
          disabled={refreshMutation.isLoading}
        >
          <T keyName="global_cancel_button" defaultValue="Cancel" />
        </Button>
        <LoadingButton
          data-cy="app-refresh-submit"
          variant="contained"
          color="primary"
          loading={refreshMutation.isLoading}
          disabled={!preview}
          onClick={handleConfirm}
        >
          <T keyName="app_refresh_submit" defaultValue="Approve & update" />
        </LoadingButton>
      </DialogActions>
    </AppRegisterDialogShell>
  );
};

const ScopeGroup = ({
  scopes,
  heading,
  dataCy,
  chipProps,
}: {
  scopes: string[];
  heading: React.ReactNode;
  dataCy: string;
  chipProps?: {
    color?: 'default' | 'info' | 'warning';
    variant?: 'filled' | 'outlined';
  };
}) => {
  if (scopes.length === 0) {
    return null;
  }
  return (
    <Box mb={2}>
      <Typography variant="body2" mb={1}>
        {heading}
      </Typography>
      <AppScopeChips scopes={scopes} dataCy={dataCy} {...chipProps} />
    </Box>
  );
};
