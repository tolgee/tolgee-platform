import { ReactNode, useState } from 'react';
import {
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
  Link,
  MenuItem,
  styled,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { ChevronDown, ChevronUp } from '@untitled-ui/icons-react';
import { Formik, useFormikContext } from 'formik';

import { BoxLoading } from 'tg.component/common/BoxLoading';
import { Select } from 'tg.component/common/form/fields/Select';
import { TextField } from 'tg.component/common/form/fields/TextField';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { LabelHint } from 'tg.component/common/LabelHint';
import { StyledInputLabel } from 'tg.component/common/TextField';
import { GitHub } from 'tg.component/CustomIcons';
import { Validation } from 'tg.constants/GlobalValidationSchema';
import { useProject } from 'tg.hooks/useProject';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';

import { useGoToGitHub } from './gitConnect';
import { GIT_FORMATS } from './gitFormats';
import {
  GIT_SCHEDULES,
  GitPushSchedule,
  GitScheduleLabel,
} from './gitSchedule';

type RepositoryModel = components['schemas']['GitAvailableRepositoryModel'];

type Values = {
  repositoryId: number | '';
  gitBranch: string;
  fileStructureTemplate: string;
  format: string;
  pushSchedule: GitPushSchedule;
  commitMessage: string;
};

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

const StyledFormContent = styled(DialogContent)`
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: ${({ theme }) => theme.spacing(2.5, 3)};
  margin-top: 8px;
  width: 85vw;
  max-width: 700px;
`;

const StyledWide = styled('div')`
  grid-column: 1 / span 2;
  display: grid;
`;

const StyledFiles = styled('div')`
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  align-items: start;
  gap: ${({ theme }) => theme.spacing(0, 3)};
  padding: ${({ theme }) => theme.spacing(1.25, 1.75, 0.5)};
  border: 1px solid ${({ theme }) => theme.palette.divider};
  border-radius: ${({ theme }) => theme.shape.borderRadius}px;
  background: ${({ theme }) => theme.palette.emphasis[50]};
`;

const StyledHelp = styled('div')`
  ${({ theme }) => theme.typography.caption};
  color: ${({ theme }) => theme.palette.text.secondary};
`;

const StyledAdvancedHeader = styled('div')`
  display: flex;
  align-items: center;
  justify-self: start;
  gap: ${({ theme }) => theme.spacing(0.5)};
  min-height: 40px;
  ${({ theme }) => theme.typography.subtitle2};
  cursor: pointer;
`;

type Props = {
  onClose: () => void;
};

export const GitConnectDialog = ({ onClose }: Props) => {
  const { t } = useTranslate();
  const project = useProject();
  const messaging = useMessage();

  const repositoriesLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/github/repositories',
    method: 'get',
    path: { projectId: project.id },
  });

  const createMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories',
    method: 'post',
    invalidatePrefix: '/v2/projects/{projectId}/git-repositories',
  });

  const repositories = repositoriesLoadable.data ?? [];
  const first = repositories[0];

  return (
    <Dialog open onClose={onClose} maxWidth="md" data-cy="git-connect-dialog">
      <DialogTitle>{t('git_connect_title', 'Connect repository')}</DialogTitle>
      {repositoriesLoadable.isLoading && (
        <StyledProviderContent>
          <BoxLoading />
        </StyledProviderContent>
      )}
      {!repositoriesLoadable.isLoading && !first && (
        <ProviderStep onClose={onClose} />
      )}
      {first && (
        <Formik<Values>
          initialValues={{
            repositoryId: first.id,
            gitBranch: first.defaultBranch,
            fileStructureTemplate: '',
            format: 'generic_structured_json',
            pushSchedule: 'QUIET',
            commitMessage: 'i18n: update translations',
          }}
          validationSchema={Validation.GIT_CONNECT_FORM(t)}
          validateOnBlur={false}
          onSubmit={(values, actions) => {
            const format = GIT_FORMATS.find((f) => f.id === values.format)!;
            createMutation.mutate(
              {
                path: { projectId: project.id },
                content: {
                  'application/json': {
                    repositoryId: Number(values.repositoryId),
                    gitBranch: values.gitBranch,
                    fileStructureTemplate: values.fileStructureTemplate,
                    commitMessage: values.commitMessage,
                    pushSchedule: values.pushSchedule,
                    format: format.format,
                    structureDelimiter: format.defaultStructureDelimiter ?? '',
                  },
                },
              },
              {
                onSuccess() {
                  onClose();
                  messaging.success(
                    <T
                      keyName="git_connect_success"
                      defaultValue="Repository connected"
                    />
                  );
                },
                onSettled() {
                  actions.setSubmitting(false);
                },
              }
            );
          }}
        >
          {({ handleSubmit }) => (
            <>
              <StyledFormContent>
                <ConnectFields repositories={repositories} />
              </StyledFormContent>
              <DialogActions>
                <Button onClick={onClose} data-cy="git-connect-cancel">
                  {t('global_cancel_button')}
                </Button>
                <LoadingButton
                  onClick={() => handleSubmit()}
                  color="primary"
                  variant="contained"
                  loading={createMutation.isLoading}
                  data-cy="git-connect-save"
                >
                  {t('git_connect_save', 'Connect')}
                </LoadingButton>
              </DialogActions>
            </>
          )}
        </Formik>
      )}
    </Dialog>
  );
};

const ProviderStep = ({ onClose }: Props) => {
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

const ConnectFields = ({
  repositories,
}: {
  repositories: RepositoryModel[];
}) => {
  const { t } = useTranslate();
  const project = useProject();
  const gitHub = useGoToGitHub();
  const { values, setFieldValue } = useFormikContext<Values>();
  const [advancedOpen, setAdvancedOpen] = useState(false);

  const branchesLoadable = useApiQuery({
    url: '/v2/projects/{projectId}/git-integration/github/repositories/{repositoryId}/branches',
    method: 'get',
    path: { projectId: project.id, repositoryId: Number(values.repositoryId) },
    options: { enabled: values.repositoryId !== '' },
    // The default branch is already offered, so a failed list must not take over the page.
    fetchOptions: { disableAutoErrorHandle: true },
  });

  const branchNames = branchesLoadable.data?.map((branch) => branch.name) ?? [];
  // The default branch is offered before the list arrives, so the form is usable right away.
  const branchOptions = branchNames.includes(values.gitBranch)
    ? branchNames
    : [values.gitBranch, ...branchNames];

  function handleRepositoryChange(repositoryId: number) {
    const repository = repositories.find((r) => r.id === repositoryId);
    setFieldValue('repositoryId', repositoryId);
    setFieldValue('gitBranch', repository?.defaultBranch ?? '');
  }

  return (
    <>
      <StyledWide>
        <Select
          name="repositoryId"
          label={t('git_connect_repository', 'Repository')}
          onChange={(e) => handleRepositoryChange(Number(e.target.value))}
          renderValue={(id) => (
            <Box display="flex" alignItems="center" gap={1.25}>
              <GitHub width={18} height={18} />
              {repositories.find((r) => r.id === id)?.fullName}
            </Box>
          )}
          minHeight={false}
          data-cy="git-connect-repository-select"
        >
          {repositories.map((repository) => (
            <MenuItem
              key={repository.id}
              value={repository.id}
              data-cy="git-connect-repository-item"
            >
              {repository.fullName}
            </MenuItem>
          ))}
        </Select>
        <StyledHelp sx={{ mt: 0.5 }}>
          <T
            keyName="git_connect_missing_repository"
            defaultValue="Can't find your repository? <refresh>Refresh from GitHub</refresh> or <access>change access on GitHub</access>."
            params={{
              refresh: <GitHubLink onClick={gitHub.signIn} />,
              access: <GitHubLink onClick={gitHub.changeAccess} />,
            }}
          />
        </StyledHelp>
      </StyledWide>

      <Box display="grid" alignContent="start">
        <Select
          name="gitBranch"
          label={
            <LabelHint
              title={t(
                'git_connect_branch_hint',
                'Translations go to this Git branch.'
              )}
            >
              {t('git_connect_branch', 'Git branch')}
            </LabelHint>
          }
          minHeight={false}
          data-cy="git-connect-branch-select"
        >
          {branchOptions.map((branch) => (
            <MenuItem
              key={branch}
              value={branch}
              data-cy="git-connect-branch-item"
            >
              {branch}
            </MenuItem>
          ))}
        </Select>
        {branchesLoadable.isError && (
          <StyledHelp sx={{ mt: 0.5 }} data-cy="git-connect-branches-error">
            {t(
              'git_connect_branches_error',
              'Could not load the branches from GitHub.'
            )}
          </StyledHelp>
        )}
      </Box>

      <StyledWide>
        <StyledInputLabel>
          {t('git_connect_files', 'Translation files')}
        </StyledInputLabel>
        <StyledFiles>
          <TextField
            name="fileStructureTemplate"
            label={t('git_connect_path', 'Path')}
            placeholder={t('git_connect_path_placeholder', 'e.g. {example}', {
              example: 'i18n/{languageTag}.json',
            })}
            data-cy="git-connect-path"
          />
          <Select
            name="format"
            label={t('git_connect_format', 'Format')}
            data-cy="git-connect-format-select"
          >
            {GIT_FORMATS.map((format) => (
              <MenuItem
                key={format.id}
                value={format.id}
                data-cy="git-connect-format-item"
              >
                {format.name}
              </MenuItem>
            ))}
          </Select>
        </StyledFiles>
      </StyledWide>

      <Select
        name="pushSchedule"
        label={t('git_connect_schedule', 'Push changes')}
        minHeight={false}
        data-cy="git-connect-schedule-select"
      >
        {GIT_SCHEDULES.map((schedule) => (
          <MenuItem
            key={schedule}
            value={schedule}
            data-cy="git-connect-schedule-item"
          >
            <GitScheduleLabel schedule={schedule} />
          </MenuItem>
        ))}
      </Select>

      <StyledWide>
        <StyledAdvancedHeader
          onClick={() => setAdvancedOpen(!advancedOpen)}
          data-cy="git-connect-advanced-toggle"
        >
          {t('export_advanced_settings_title', 'Advanced settings')}
          <IconButton
            size="small"
            sx={{ my: -1 }}
            aria-expanded={advancedOpen}
            aria-label={t(
              'export_advanced_settings_toggle',
              'Advanced settings'
            )}
          >
            {advancedOpen ? (
              <ChevronUp width={20} height={20} />
            ) : (
              <ChevronDown width={20} height={20} />
            )}
          </IconButton>
        </StyledAdvancedHeader>
        {advancedOpen && (
          <Box
            display="grid"
            gridTemplateColumns="repeat(2, minmax(0, 1fr))"
            gap={3}
            mt={0.5}
          >
            <TextField
              name="commitMessage"
              label={t('git_connect_commit_message', 'Commit message/PR title')}
              minHeight={false}
              data-cy="git-connect-commit-message"
            />
          </Box>
        )}
      </StyledWide>
    </>
  );
};

const GitHubLink = ({
  onClick,
  children,
}: {
  onClick: () => void;
  children?: ReactNode;
}) => (
  <Link component="button" type="button" onClick={onClick}>
    {children}
  </Link>
);
