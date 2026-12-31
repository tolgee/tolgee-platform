import { useEffect } from 'react';
import { Box, Link } from '@mui/material';
import { T } from '@tolgee/react';
import { useFormikContext } from 'formik';

import { useProject } from 'tg.hooks/useProject';
import { components } from 'tg.service/apiSchema.generated';
import { useApiQuery } from 'tg.service/http/useQueryApi';

import {
  GitChosenRepositoryFields,
  StyledWide,
} from 'tg.ee.module/developer/git/GitChosenRepositoryFields';
import {
  GitProviderType,
  GitRepositoryTarget,
  useGoToGitHub,
} from 'tg.ee.module/developer/git/gitConnect';
import { GitConnectValues } from 'tg.ee.module/developer/git/gitConnectValues';
import { GitHubLink } from 'tg.ee.module/developer/git/GitHubLink';
import {
  GitRepositoryField,
  RepositoryOption,
} from 'tg.ee.module/developer/git/GitRepositoryField';
import { GitTokenInfo } from 'tg.ee.module/developer/git/GitTokenInfo';
import { GitFilesStatus } from 'tg.ee.module/developer/git/GitTranslationFiles';
import { GitWaitingNotice } from 'tg.ee.module/developer/git/GitWaitingNotice';
import { StyledHelp } from 'tg.ee.module/developer/git/StyledHelp';

type RepositoryModel = components['schemas']['GitAvailableRepositoryModel'];
type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];
type LanguageModel = components['schemas']['LanguageModel'];

type Props = {
  provider: GitProviderType;
  repositories: RepositoryModel[];
  languages: LanguageModel[];
  connection?: ConnectionModel;
  waiting: boolean;
  tokensAdded: number;
  onAddToken: () => void;
  onChangeToken: () => void;
  noFiles: boolean;
  onFilesStatusChange: (status: GitFilesStatus) => void;
};

export const GitConnectFields = ({
  provider,
  repositories,
  languages,
  connection,
  waiting,
  tokensAdded,
  onAddToken,
  onChangeToken,
  noFiles,
  onFilesStatusChange,
}: Props) => {
  const project = useProject();
  const gitHub = useGoToGitHub();
  const { values, setFieldValue } = useFormikContext<GitConnectValues>();

  const repository: GitRepositoryTarget | undefined =
    values.repositoryId === ''
      ? undefined
      : {
          provider,
          repositoryId: values.repositoryId,
          accessTokenId: values.accessTokenId,
        };

  const branchesLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/available-repositories/{repositoryId}/branches',
    method: 'get',
    path: { projectId: project.id, repositoryId: Number(values.repositoryId) },
    query: { provider, accessTokenId: values.accessTokenId },
    options: { enabled: values.repositoryId !== '' },
    // The default branch is already offered, so a failed list must not take over the page.
    fetchOptions: { disableAutoErrorHandle: true },
  });

  const branchNames = branchesLoadable.data?.map((branch) => branch.name) ?? [];
  // The default branch is offered before the list arrives, so the form is usable right away.
  const branchOptions = branchNames.includes(values.gitBranch)
    ? branchNames
    : [values.gitBranch, ...branchNames];

  const repositoryOptions: RepositoryOption[] = connection
    ? [
        {
          id: connection.repositoryId,
          fullName: connection.repositoryFullName,
          accessTokenId: connection.accessToken?.id,
        },
      ]
    : repositories;

  // Without files there are no keys to update, and nothing would ever be pushed.
  useEffect(() => {
    if (noFiles && values.pushKeys === 'EXISTING') {
      setFieldValue('pushKeys', 'ALL');
    }
  }, [noFiles]);

  function handleRepositoryChange(chosen: RepositoryOption) {
    const model = repositories.find(
      (r) => r.id === chosen.id && r.accessTokenId === chosen.accessTokenId
    );
    setFieldValue('repositoryId', chosen.id);
    setFieldValue('accessTokenId', chosen.accessTokenId);
    setFieldValue('gitBranch', model?.defaultBranch ?? '');
  }

  return (
    <>
      <StyledWide>
        <GitRepositoryField
          key={tokensAdded}
          provider={provider}
          repositories={repositoryOptions}
          value={
            repository && {
              id: repository.repositoryId,
              fullName: '',
              accessTokenId: repository.accessTokenId,
            }
          }
          onChange={handleRepositoryChange}
          disabled={Boolean(connection)}
          autoOpen={tokensAdded > 0}
        />
        {!connection && provider === 'GITLAB' && (
          <StyledHelp sx={{ mt: 0.5 }}>
            <T
              keyName="git_connect_missing_repository_help_gitlab"
              params={{
                add: (
                  <Link
                    component="button"
                    type="button"
                    onClick={onAddToken}
                    sx={{ verticalAlign: 'baseline' }}
                    data-cy="git-connect-add-token"
                  />
                ),
              }}
            />
          </StyledHelp>
        )}
        {connection?.accessToken && (
          <StyledHelp sx={{ mt: 0.5 }} data-cy="git-connect-token-info">
            <GitTokenInfo
              token={connection.accessToken}
              onChange={onChangeToken}
            />
          </StyledHelp>
        )}
        {!connection && provider === 'GITHUB' && (
          <StyledHelp sx={{ mt: 0.5 }}>
            <T
              keyName="git_connect_missing_repository_help"
              params={{
                access: <GitHubLink onClick={gitHub.changeAccess} />,
              }}
            />
          </StyledHelp>
        )}
        {!connection && waiting && (
          <Box mt={1.5}>
            <GitWaitingNotice />
          </Box>
        )}
      </StyledWide>

      {repository && (
        <GitChosenRepositoryFields
          repository={repository}
          branchOptions={branchOptions}
          branchesFailed={branchesLoadable.isError && !connection}
          isProtected={
            branchesLoadable.data?.find((b) => b.name === values.gitBranch)
              ?.isProtected ?? false
          }
          languages={languages}
          connection={connection}
          noFiles={noFiles}
          onFilesStatusChange={onFilesStatusChange}
        />
      )}
    </>
  );
};
