import { useState } from 'react';
import {
  Button,
  DialogActions,
  DialogContent,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { useOrganization } from 'tg.views/organizations/useOrganization';
import { useApiMutation } from 'tg.service/http/useQueryApi';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { components } from 'tg.service/apiSchema.generated';
import { ApiError } from 'tg.service/http/ApiError';
import { AppRegisterDialogShell } from 'tg.component/apps/AppRegisterDialogShell';
import { AppRegisterUrlStep } from 'tg.component/apps/AppRegisterUrlStep';
import { AppRegisterConsentStep } from 'tg.component/apps/AppRegisterConsentStep';
import {
  AppRegisterCredentialsStep,
  shouldBlockCredentialsDismiss,
} from 'tg.component/apps/AppRegisterCredentialsStep';
import { AppRegisterError } from 'tg.component/apps/AppRegisterError';
import { useAppRegisterState } from 'tg.component/apps/useAppRegisterState';
import { OWNED_APPS_PREFIX } from 'tg.views/organizations/apps/ownedApps/ownedAppsConstants';
import { INSTALLED_APPS_INVALIDATE_PREFIXES } from 'tg.views/organizations/apps/installedApps/installedAppsConstants';

type AppRegisteredModel = components['schemas']['AppRegisteredModel'];

type Props = {
  open: boolean;
  onClose: () => void;
};

const INVALIDATE_PREFIXES = [
  ...INSTALLED_APPS_INVALIDATE_PREFIXES,
  OWNED_APPS_PREFIX,
] as const;

export const InstallAppDialog = ({ open, onClose }: Props) => {
  const organization = useOrganization();
  const { t } = useTranslate();
  const [notRegistered, setNotRegistered] = useState(false);
  const [issuedApp, setIssuedApp] = useState<AppRegisteredModel | null>(null);

  const previewMutation = useApiMutation({
    url: '/v2/organizations/{organizationId}/apps/preview',
    method: 'post',
    fetchOptions: { disableAutoErrorHandle: true },
  });

  const installMutation = useApiMutation({
    url: '/v2/organizations/{organizationId}/apps',
    method: 'post',
    fetchOptions: { disableAutoErrorHandle: true },
    invalidatePrefix: [...INVALIDATE_PREFIXES],
  });

  const registerMutation = useApiMutation({
    url: '/v2/organizations/{organizationId}/owned-apps',
    method: 'post',
    fetchOptions: { disableAutoErrorHandle: true },
    invalidatePrefix: [...INVALIDATE_PREFIXES],
  });

  const state = useAppRegisterState(() => {
    previewMutation.reset();
    installMutation.reset();
    registerMutation.reset();
    setNotRegistered(false);
    setIssuedApp(null);
    onClose();
  });

  const handlePreview = () => {
    if (!organization) return;
    installMutation.reset();
    registerMutation.reset();
    previewMutation.mutate(
      {
        path: { organizationId: organization.id },
        content: {
          'application/json': { manifestUrl: state.manifestUrl, install: true },
        },
      },
      { onSuccess: state.setPreview }
    );
  };

  const consentRequest = () => ({
    path: { organizationId: organization!.id },
    content: {
      'application/json': {
        manifestUrl: state.manifestUrl,
        manifestHash: state.preview!.manifestHash,
        install: true,
      },
    },
  });

  const handleInstall = () => {
    if (!organization || !state.preview) return;
    installMutation.mutate(consentRequest(), {
      onSuccess: () => state.close(),
      onError: (error) => {
        if (error.code === 'app_not_registered') {
          setNotRegistered(true);
          return;
        }
        if (error.code === 'app_manifest_changed') {
          state.back();
        }
      },
    });
  };

  const handleRegister = () => {
    if (!organization || !state.preview) return;
    registerMutation.mutate(consentRequest(), {
      onSuccess: (data) => {
        if (data.clientSecret) {
          setIssuedApp(data);
          return;
        }
        state.close();
      },
      onError: (error) => {
        if (error.code === 'app_manifest_changed') {
          setNotRegistered(false);
          state.back();
        }
      },
    });
  };

  const getScreen = () => {
    if (issuedApp) return 'credentials' as const;
    if (notRegistered) return 'not-registered' as const;
    return state.step;
  };

  const screen = getScreen();
  const disableDismiss =
    previewMutation.isLoading ||
    installMutation.isLoading ||
    registerMutation.isLoading ||
    (screen === 'credentials' &&
      issuedApp !== null &&
      shouldBlockCredentialsDismiss(issuedApp));

  return (
    <AppRegisterDialogShell
      open={open}
      onClose={state.close}
      disableDismiss={disableDismiss}
      dataCy="app-install-dialog"
      title={
        <T keyName="app_install_dialog_title" defaultValue="Install app" />
      }
    >
      {screen === 'url' && (
        <AppRegisterUrlStep
          value={state.manifestUrl}
          onChange={state.setManifestUrl}
          onSubmit={handlePreview}
          onCancel={state.close}
          loading={previewMutation.isLoading}
          errorNode={
            <AppRegisterError
              error={
                previewMutation.error ??
                installMutation.error ??
                registerMutation.error
              }
              dataCy="app-register-error"
            />
          }
          fieldLabel={t('app_install_manifest_url_label', 'Manifest URL')}
          fieldHelperText={t(
            'app_install_manifest_url_helper',
            'URL to the app manifest.json file.'
          )}
          submitLabel={
            <T keyName="app_install_continue" defaultValue="Continue" />
          }
          fieldDataCy="app-install-manifest-url"
          submitDataCy="app-install-continue"
        />
      )}

      {screen === 'consent' && state.preview && (
        <AppRegisterConsentStep
          preview={state.preview}
          loading={installMutation.isLoading}
          errorNode={
            <AppRegisterError
              error={installMutation.error}
              dataCy="app-register-error"
            />
          }
          onBack={state.back}
          onSubmit={handleInstall}
          intro={
            <T
              keyName="app_install_consent_intro"
              defaultValue="This app requests the following permissions"
            />
          }
          noScopesLabel={
            <T
              keyName="app_install_consent_no_scopes"
              defaultValue="No scopes requested."
            />
          }
          backLabel={<T keyName="app_install_back" defaultValue="Back" />}
          submitLabel={
            <T keyName="app_install_submit" defaultValue="Approve & install" />
          }
          contentDataCy="app-install-consent"
          scopesDataCy="app-install-consent-scope"
          backDataCy="app-install-back"
          submitDataCy="app-install-submit"
        />
      )}

      {screen === 'not-registered' && (
        <NotRegisteredStep
          name={state.preview?.name ?? state.manifestUrl}
          error={registerMutation.error}
          loading={registerMutation.isLoading}
          onCancel={state.close}
          onRegister={handleRegister}
        />
      )}

      {screen === 'credentials' && issuedApp && (
        <AppRegisterCredentialsStep
          credentials={issuedApp}
          onClose={state.close}
          intro={
            <T
              keyName="app_install_registered_credentials_intro"
              defaultValue="{name} is registered and installed. Tolgee also sends these credentials to the app's base URL."
              params={{ name: issuedApp.name }}
            />
          }
          closeLabelWhenDelivered={
            <T
              keyName="app_install_registered_credentials_ok"
              defaultValue="OK"
            />
          }
          closeLabelWhenNotDelivered={
            <T
              keyName="app_install_registered_credentials_close"
              defaultValue="I saved them"
            />
          }
          dataCy="app-install-registered-credentials"
          closeDataCy="app-install-registered-credentials-close"
        />
      )}
    </AppRegisterDialogShell>
  );
};

const NotRegisteredStep = ({
  name,
  error,
  loading,
  onCancel,
  onRegister,
}: {
  name: string;
  error: ApiError | null | undefined;
  loading: boolean;
  onCancel: () => void;
  onRegister: () => void;
}) => (
  <>
    <DialogContent data-cy="app-install-not-registered">
      <AppRegisterError error={error} dataCy="app-register-error" />
      <Typography variant="body1" mb={1}>
        <T
          keyName="app_install_not_registered_message"
          defaultValue="{name} is not registered on this Tolgee server yet, so it cannot be installed."
          params={{ name }}
        />
      </Typography>
      <Typography variant="body2" color="text.secondary">
        <T
          keyName="app_install_not_registered_explanation"
          defaultValue="Registering it makes this organization the app's owner: you get its app-level credentials, you can rotate them, and you can remove the app from every organization that installs it. It is then installed here as well."
        />
      </Typography>
    </DialogContent>
    <DialogActions>
      <Button
        data-cy="app-install-not-registered-cancel"
        onClick={onCancel}
        disabled={loading}
      >
        <T keyName="global_cancel_button" defaultValue="Cancel" />
      </Button>
      <LoadingButton
        data-cy="app-install-not-registered-register"
        variant="contained"
        color="primary"
        loading={loading}
        onClick={onRegister}
      >
        <T
          keyName="app_install_not_registered_register"
          defaultValue="Register now"
        />
      </LoadingButton>
    </DialogActions>
  </>
);
