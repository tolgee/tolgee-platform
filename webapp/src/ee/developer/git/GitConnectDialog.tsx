import {
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  styled,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';

import { BoxLoading } from 'tg.component/common/BoxLoading';
import { GitHub } from 'tg.component/CustomIcons';
import { useProject } from 'tg.hooks/useProject';
import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';

import { useGoToGitHub } from 'tg.ee.module/developer/git/gitConnect';
import {
  GitConnectForm,
  GitHubLink,
  StyledHelp,
} from 'tg.ee.module/developer/git/GitConnectForm';

type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];

const StyledProviderContent = styled(DialogContent)`
  display: grid;
  gap: ${({ theme }) => theme.spacing(1.75)};
  width: 85vw;
  max-width: 560px;
`;

const StyledProviders = styled('div')`
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: ${({ theme }) => theme.spacing(1.5)};
`;

const StyledProvider = styled('button')`
  display: flex;
  align-items: center;
  gap: ${({ theme }) => theme.spacing(1.5)};
  height: 56px;
  padding: ${({ theme }) => theme.spacing(0, 2)};
  border: 1px solid ${({ theme }) => theme.palette.divider};
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  background: ${({ theme }) => theme.palette.background.paper};
  color: ${({ theme }) => theme.palette.text.primary};
  font: inherit;
  text-align: left;
  cursor: pointer;

  &:hover:not(:disabled),
  &:focus-visible {
    border-color: ${({ theme }) => theme.palette.primary.main};
    outline: none;
  }
`;

type Props = {
  /** The connection to edit. Without it the dialog connects a repository. */
  connection?: ConnectionModel;
  onClose: () => void;
};

export const GitConnectDialog = ({ connection, onClose }: Props) => {
  const { t } = useTranslate();
  const project = useProject();

  const repositoriesLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/github/repositories',
    method: 'get',
    path: { projectId: project.id },
    options: { enabled: !connection },
  });

  const languagesLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/languages',
    method: 'get',
    path: { projectId: project.id },
    query: { size: 1000 },
  });

  const repositories = repositoriesLoadable.data ?? [];
  const languages = languagesLoadable.data?._embedded?.languages;
  const isLoading = repositoriesLoadable.isLoading || !languages;
  const hasForm = Boolean(connection) || repositories.length > 0;

  return (
    <Dialog open onClose={onClose} maxWidth="md" data-cy="git-connect-dialog">
      <DialogTitle>
        {connection
          ? t('git_edit_title', 'Edit repository')
          : t('git_connect_title', 'Connect repository')}
      </DialogTitle>
      {isLoading && (
        <StyledProviderContent>
          <BoxLoading />
        </StyledProviderContent>
      )}
      {!isLoading && !hasForm && <ProviderStep onClose={onClose} />}
      {!isLoading && hasForm && (
        <GitConnectForm
          repositories={repositories}
          languages={languages}
          connection={connection}
          onClose={onClose}
        />
      )}
    </Dialog>
  );
};

const ProviderStep = ({ onClose }: { onClose: () => void }) => {
  const { t } = useTranslate();
  const gitHub = useGoToGitHub();

  return (
    <>
      <StyledProviderContent>
        <Typography color="text.secondary">
          {t(
            'git_connect_provider_question',
            'Where is your repository hosted?'
          )}
        </Typography>
        <StyledProviders>
          <StyledProvider
            type="button"
            disabled={gitHub.isLoading}
            onClick={gitHub.signIn}
            data-cy="git-connect-github-button"
          >
            <GitHub width={22} height={22} />
            GitHub
          </StyledProvider>
        </StyledProviders>
        <StyledHelp>
          <T
            keyName="git_connect_install_hint"
            defaultValue="No repository offered after signing in? <link>Install the app on GitHub</link>."
            params={{ link: <GitHubLink onClick={gitHub.changeAccess} /> }}
          />
        </StyledHelp>
      </StyledProviderContent>
      <DialogActions>
        <Button onClick={onClose} data-cy="git-connect-cancel">
          {t('global_cancel_button')}
        </Button>
      </DialogActions>
    </>
  );
};
