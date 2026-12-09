import { useState } from 'react';
import { Dialog, DialogContent, DialogTitle, styled } from '@mui/material';
import { useTranslate } from '@tolgee/react';

import { BoxLoading } from 'tg.component/common/BoxLoading';
import { useProject } from 'tg.hooks/useProject';
import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';

import { GitConnectForm } from 'tg.ee.module/developer/git/GitConnectForm';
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
  const [providerChosen, setProviderChosen] = useState(
    Boolean(connection) || Boolean(skipProviders)
  );

  const repositoriesLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/github/repositories',
    method: 'get',
    path: { projectId: project.id },
    options: { enabled: !connection },
  });

  const requestLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/github/installation-request',
    method: 'get',
    path: { projectId: project.id },
    options: { enabled: !connection },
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
  const isLoading = repositoriesLoadable.isLoading || !languages;
  const installed = repositories.length > 0;
  const hasForm = Boolean(connection) || (providerChosen && installed);

  return (
    <Dialog open onClose={onClose} maxWidth="md" data-cy="git-connect-dialog">
      <DialogTitle>
        {connection
          ? t('git_edit_title', 'Edit repository')
          : t('git_connect_title', 'Connect repository')}
      </DialogTitle>
      {isLoading && (
        <StyledLoading>
          <BoxLoading />
        </StyledLoading>
      )}
      {!isLoading && !hasForm && (
        <GitProviderStep
          installed={installed}
          waiting={waiting}
          onGitHub={() => setProviderChosen(true)}
          onClose={onClose}
        />
      )}
      {!isLoading && hasForm && (
        <GitConnectForm
          repositories={repositories}
          languages={languages}
          connection={connection}
          waiting={waiting}
          onBack={() => setProviderChosen(false)}
          onClose={onClose}
        />
      )}
    </Dialog>
  );
};
