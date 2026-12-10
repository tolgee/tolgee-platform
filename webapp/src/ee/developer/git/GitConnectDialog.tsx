import { useState } from 'react';
import { Dialog, DialogContent, DialogTitle, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { BoxLoading } from 'tg.component/common/BoxLoading';
import { useConfig } from 'tg.globalContext/helpers';
import { useProject } from 'tg.hooks/useProject';
import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';

import { GitProviderType } from 'tg.ee.module/developer/git/gitConnect';
import { GitConnectForm } from 'tg.ee.module/developer/git/GitConnectForm';
import { GitLabTokenStep } from 'tg.ee.module/developer/git/GitLabTokenStep';
import { GitProviderStep } from 'tg.ee.module/developer/git/GitProviderStep';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];

const StyledLoading = styled(DialogContent)`
  width: 85vw;
  max-width: 560px;
`;

type Props = {
  /** The connection to edit. Without it the dialog connects a repository. */
  connection?: ConnectionModel;
  /** Opens the form without asking for the provider, after a return from GitHub. */
  skipProviders?: boolean;
  onClose: () => void;
};

export const GitConnectDialog = ({
  connection,
  skipProviders,
  onClose,
}: Props) => {
  const { t } = useTranslate();
  const project = useProject();
  const gitHubAvailable = useConfig().git.github.enabled;
  const [provider, setProvider] = useState<GitProviderType | undefined>(
    connection?.provider ?? (skipProviders ? 'GITHUB' : undefined)
  );
  // 'first' on the way from the provider choice, 'another' from the Connect form.
  const [tokenStep, setTokenStep] = useState<'first' | 'another'>();
  const [tokenAdded, setTokenAdded] = useState(false);
  const [openRepositories, setOpenRepositories] = useState(false);

  const repositoriesLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/github/repositories',
    method: 'get',
    path: { projectId: project.id },
    options: { enabled: !connection && gitHubAvailable },
  });

  const gitLabLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/gitlab/repositories',
    method: 'get',
    path: { projectId: project.id },
    options: { enabled: !connection },
    // GitLab that cannot be asked must not take the dialog away from GitHub.
    fetchOptions: { disableAutoErrorHandle: true },
  });

  const requestLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/github/installation-request',
    method: 'get',
    path: { projectId: project.id },
    options: { enabled: !connection && gitHubAvailable },
    // The notice is an extra; the dialog works without it.
    fetchOptions: { disableAutoErrorHandle: true },
  });

  const languagesLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/languages',
    method: 'get',
    path: { projectId: project.id },
    query: { size: 1000 },
  });

  const repositories = repositoriesLoadable.data ?? [];
  const languages = languagesLoadable.data?._embedded?.languages;
  const waiting = requestLoadable.data?.waiting ?? false;
  const gitLabRepositories = gitLabLoadable.data ?? [];
  const isLoading =
    (gitHubAvailable && repositoriesLoadable.isLoading) ||
    gitLabLoadable.isLoading ||
    // The list is read again after a token was added.
    (tokenAdded && gitLabLoadable.isFetching) ||
    !languages;
  const installed = repositories.length > 0;
  const hasForm =
    !tokenStep &&
    (Boolean(connection) ||
      provider === 'GITLAB' ||
      (provider === 'GITHUB' && installed));

  function title() {
    if (tokenStep === 'first') {
      return t('git_gitlab_connect_title', 'Connect GitLab');
    }
    if (tokenStep === 'another') {
      return t('git_gitlab_add_token_title', 'Add access token');
    }
    if (connection) {
      return t('git_edit_title', 'Edit repository');
    }
    return t('git_connect_title', 'Connect repository');
  }

  return (
    <Dialog open onClose={onClose} maxWidth="md" data-cy="git-connect-dialog">
      <DialogTitle>{title()}</DialogTitle>
      {isLoading && (
        <StyledLoading>
          <BoxLoading />
        </StyledLoading>
      )}
      {!isLoading && tokenStep && (
        <GitLabTokenStep
          another={tokenStep === 'another'}
          onBack={() => setTokenStep(undefined)}
          onClose={onClose}
          onAdded={() => {
            setProvider('GITLAB');
            setTokenAdded(true);
            setOpenRepositories(tokenStep === 'another');
            setTokenStep(undefined);
          }}
        />
      )}
      {!isLoading && !tokenStep && !hasForm && (
        <GitProviderStep
          gitHubAvailable={gitHubAvailable}
          installed={installed}
          waiting={waiting}
          gitLabConnected={gitLabRepositories.length > 0}
          onGitHub={() => setProvider('GITHUB')}
          onGitLab={() => {
            if (gitLabRepositories.length > 0) {
              setProvider('GITLAB');
              return;
            }
            setTokenStep('first');
          }}
          onClose={onClose}
        />
      )}
      {!isLoading && hasForm && (
        <GitConnectForm
          provider={provider ?? 'GITHUB'}
          repositories={
            provider === 'GITLAB' ? gitLabRepositories : repositories
          }
          languages={languages}
          connection={connection}
          waiting={waiting && provider === 'GITHUB'}
          openRepositories={openRepositories}
          onBack={() => {
            setProvider(undefined);
            setTokenAdded(false);
            setOpenRepositories(false);
          }}
          onAddToken={() => setTokenStep('another')}
          onClose={onClose}
        />
      )}
    </Dialog>
  );
};
