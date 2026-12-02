import { Alert, Box, Typography } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { BoxLoading } from 'tg.component/common/BoxLoading';
import { DisabledFeatureBanner } from 'tg.component/common/DisabledFeatureBanner';
import { useConfig, useEnabledFeatures } from 'tg.globalContext/helpers';
import { useProject } from 'tg.hooks/useProject';
import { useProjectPermissions } from 'tg.hooks/useProjectPermissions';
import { useApiQuery } from 'tg.service/http/useQueryApi';

import { GitRepositoryCard } from './GitRepositoryCard';

export const GitList = () => {
  const project = useProject();
  const { t } = useTranslate();
  const config = useConfig();
  const features = useEnabledFeatures();
  const { satisfiesPermission } = useProjectPermissions();

  const isConfigured = config.git.github.enabled;
  const isEnabled = features.isEnabled('GIT_INTEGRATION');
  const canManage = satisfiesPermission('git.manage');
  const canPush = satisfiesPermission('git.push');

  const connectionsLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-repositories',
    method: 'get',
    path: { projectId: project.id },
    options: { enabled: isConfigured },
  });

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

  return (
    <Box mt={4}>
      <Box pb={1.5}>
        <Typography component="h5" variant="h5" data-cy="git-subtitle">
          {t('git_subtitle', 'Project Git Repositories')}
        </Typography>
      </Box>
      <Box pb={3}>
        {t(
          'git_hint',
          'Push translations to your repository as a pull request with only the strings that changed.'
        )}
      </Box>

      <Box display="grid" gap={2}>
        {connections.map((connection) => (
          <GitRepositoryCard
            key={connection.id}
            data={connection}
            canPush={canPush && isEnabled}
            canManage={canManage}
          />
        ))}
      </Box>

      {connections.length === 0 && (
        <Box display="flex" justifyContent="center" data-cy="git-empty">
          {t('git_empty', 'No repository connected yet.')}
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
    </Box>
  );
};
