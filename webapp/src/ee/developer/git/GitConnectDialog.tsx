import { useState } from 'react';
import { Dialog, DialogContent, DialogTitle, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { BoxLoading } from 'tg.component/common/BoxLoading';
import { useConfig } from 'tg.globalContext/helpers';
import { useProject } from 'tg.hooks/useProject';
import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';

import {
  GitProviderContext,
  GitProviderType,
} from 'tg.ee.module/developer/git/gitConnect';
import { GitConnectForm } from 'tg.ee.module/developer/git/GitConnectForm';
import {
  GitLabTokenDialog,
  GitLabTokenStep,
} from 'tg.ee.module/developer/git/GitLabTokenStep';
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
  // 'first' on the way from the provider choice. The others open over the form: 'another' token
  // from Connect, and 'change' of the kept token from Edit.
  const [tokenStep, setTokenStep] = useState<'first' | 'another' | 'change'>();
  /** Counts the tokens added from the form: the Repository list opens again after each. */
  const [tokensAdded, setTokensAdded] = useState(0);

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
    !languages;
  const installed = repositories.length > 0;
  const hasForm =
    tokenStep !== 'first' &&
    (Boolean(connection) ||
      provider === 'GITLAB' ||
      (provider === 'GITHUB' && installed));

  function title() {
    if (tokenStep === 'first') {
      return t('git_gitlab_connect_title', 'Connect GitLab');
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
      {!isLoading && tokenStep === 'first' && (
        <GitLabTokenStep
          onBack={() => setTokenStep(undefined)}
          onClose={onClose}
          onDone={() => {
            setProvider('GITLAB');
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
        <GitProviderContext.Provider value={provider ?? 'GITHUB'}>
          <GitConnectForm
            provider={provider ?? 'GITHUB'}
            repositories={
              provider === 'GITLAB' ? gitLabRepositories : repositories
            }
            languages={languages}
            connection={connection}
            waiting={waiting && provider === 'GITHUB'}
            tokensAdded={tokensAdded}
            onBack={() => setProvider(undefined)}
            onAddToken={() => setTokenStep('another')}
            onChangeToken={() => setTokenStep('change')}
            onClose={onClose}
          />
        </GitProviderContext.Provider>
      )}
      {tokenStep === 'another' && (
        <GitLabTokenDialog
          another
          onBack={() => setTokenStep(undefined)}
          onClose={onClose}
          onDone={() => {
            setTokensAdded((count) => count + 1);
            setTokenStep(undefined);
          }}
        />
      )}
      {tokenStep === 'change' && (
        <GitLabTokenDialog
          changedTokenId={connection?.accessToken?.id}
          onBack={() => setTokenStep(undefined)}
          onClose={onClose}
          onDone={() => setTokenStep(undefined)}
        />
      )}
    </Dialog>
  );
};
