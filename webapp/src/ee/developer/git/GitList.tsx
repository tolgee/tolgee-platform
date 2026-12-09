import { useEffect, useState } from 'react';
import { focusManager } from 'react-query';
import { useHistory, useLocation } from 'react-router-dom';
import { Alert, Box, Button, Typography } from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Plus } from '@untitled-ui/icons-react';

import { BoxLoading } from 'tg.component/common/BoxLoading';
import { DisabledFeatureBanner } from 'tg.component/common/DisabledFeatureBanner';
import { useConfig, useEnabledFeatures } from 'tg.globalContext/helpers';
import { useProject } from 'tg.hooks/useProject';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { useUrlSearch } from 'tg.hooks/useUrlSearch';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';

import { isOpenState } from 'tg.ee.module/developer/git/gitBranchState';

import { GitConnectDialog } from './GitConnectDialog';
import { GIT_CONNECT_OPEN_PARAM } from './GitHubCallbackHandler';
import { GitRepositoryCard } from './GitRepositoryCard';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];

function hasOpenPullRequest(connection: ConnectionModel) {
  return connection.branches.some((branch) =>
    isOpenState(branch.pullRequestState)
  );
}

export const GitList = () => {
  const project = useProject();
  const { t } = useTranslate();
  const config = useConfig();
  const features = useEnabledFeatures();
  const { satisfiesPermission } = useProjectPermissions();
  const history = useHistory();
  const location = useLocation();
  const search = useUrlSearch();
  const returnedFromGitHub = search[GIT_CONNECT_OPEN_PARAM] === '1';
  const [connectOpen, setConnectOpen] = useState(returnedFromGitHub);

  const [loadedProjectId, setLoadedProjectId] = useState<number>();
  const loaded = loadedProjectId === project.id;

  function closeConnect() {
    setConnectOpen(false);
    history.replace(location.pathname);
  }

  const isConfigured = config.git.github.enabled;
  const isEnabled = features.isEnabled('GIT_INTEGRATION');
  const canManage = satisfiesPermission('git.manage');
  const canPush = satisfiesPermission('git.push');
  const canConnect = canManage && isEnabled;

  const checkPullRequests = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/pull-requests/check',
    method: 'post',
    invalidatePrefix: '/v2/projects/{projectId}/git-repositories',
    fetchOptions: { disableErrorNotification: true },
  });

  const connectionsLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-repositories',
    method: 'get',
    path: { projectId: project.id },
    options: {
      enabled: isConfigured,
      refetchInterval: 30_000,
      noGlobalLoading: true,
      // The cards show what is stored first, then the provider is asked.
      onSuccess: (data) => {
        if (loaded) return;
        setLoadedProjectId(project.id);
        askAboutPullRequests(data._embedded?.gitRepositoryConnections);
      },
    },
    // Only the first load may report a failure. A failed background refresh keeps the list as it
    // is; the global error dialog would otherwise reopen every 30 seconds over an open dialog.
    fetchOptions: {
      disableAutoErrorHandle: loaded,
      disableErrorNotification: loaded,
    },
  });

  /**
   * A merge, an approval, a commit or a close made on the provider shows right away, without
   * waiting for the regular check: when the tab is opened and when the user comes back to it.
   */
  function askAboutPullRequests(connections: ConnectionModel[] | undefined) {
    if (!connections?.some(hasOpenPullRequest)) return;
    if (!isEnabled || checkPullRequests.isLoading) return;
    checkPullRequests.mutate({ path: { projectId: project.id } });
  }

  useEffect(() =>
    focusManager.subscribe(() => {
      if (!focusManager.isFocused()) return;
      askAboutPullRequests(
        connectionsLoadable.data?._embedded?.gitRepositoryConnections
      );
    })
  );

  if (!isConfigured) {
    return (
      <Box mt={6}>
        <Alert severity="info" data-cy="git-not-configured">
          {t(
            'git_not_configured_message',
            'Git integration is not set up on this server.'
          )}
        </Alert>
      </Box>
    );
  }

  if (connectionsLoadable.isLoading) {
    return (
      <Box mt={6}>
        <BoxLoading />
      </Box>
    );
  }

  const connections =
    connectionsLoadable.data?._embedded?.gitRepositoryConnections ?? [];
  const isEmpty = connections.length === 0;

  return (
    <Box mt={4}>
      <Box
        display="flex"
        justifyContent="space-between"
        alignItems="center"
        flexWrap="wrap"
        gap={2}
        pb={1.5}
        minHeight={52}
      >
        <Typography component="h5" variant="h5" data-cy="git-subtitle">
          {t('git_subtitle', 'Project Git Repositories')}
        </Typography>
        {isEmpty && (
          <Button
            variant="contained"
            color="primary"
            onClick={() => setConnectOpen(true)}
            disabled={!canConnect}
            startIcon={<Plus width={19} height={19} />}
            data-cy="git-connect-button"
          >
            {t('git_connect_button', 'Repository')}
          </Button>
        )}
      </Box>
      <Box pb={5}>
        {t(
          'git_hint',
          'A pull request is opened in your repository when translations are ready, with only the strings that changed. Keys created in Tolgee are added to the files too.'
        )}
      </Box>

      {isEmpty && (
        <Box display="flex" justifyContent="center" data-cy="git-empty">
          <T
            keyName="global_empty_list_message"
            defaultValue="This list is empty. Add something to continue."
          />
        </Box>
      )}

      <Box display="grid" gap={3}>
        {connections.map((connection) => (
          <GitRepositoryCard
            key={connection.id}
            data={connection}
            canPush={canPush && isEnabled}
            canManage={canManage}
            canEdit={canConnect}
            checking={
              checkPullRequests.isLoading && hasOpenPullRequest(connection)
            }
          />
        ))}
      </Box>

      {!isEmpty && (
        <Box display="flex" mt={1.5}>
          <Button
            size="small"
            color="inherit"
            onClick={() => setConnectOpen(true)}
            disabled={!canConnect}
            startIcon={<Plus width={16} height={16} />}
            data-cy="git-connect-another-button"
          >
            {t('git_connect_another_button', 'Connect another repository')}
          </Button>
        </Box>
      )}

      {!isEnabled && (
        <Box mt={6}>
          <DisabledFeatureBanner
            customMessage={t(
              'git_not_enabled_message',
              "Your plan doesn't include the Git integration feature. Upgrade your plan to access this feature."
            )}
          />
        </Box>
      )}

      {connectOpen && (
        <GitConnectDialog
          skipProviders={returnedFromGitHub}
          onClose={closeConnect}
        />
      )}
    </Box>
  );
};
