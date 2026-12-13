import { ReactNode, useEffect, useState } from 'react';
import {
  Box,
  Button,
  DialogActions,
  DialogContent,
  Link,
  MenuItem,
  styled,
  Typography,
} from '@mui/material';
import { T, useTranslate } from '@tolgee/react';
import { Formik, useFormikContext } from 'formik';

import { Select } from 'tg.component/common/form/fields/Select';
import LoadingButton from 'tg.component/common/form/LoadingButton';
import { LabelHint } from 'tg.component/common/LabelHint';
import { StyledInputLabel } from 'tg.component/common/TextField';
import { Validation } from 'tg.constants/GlobalValidationSchema';
import { StateType } from 'tg.constants/translationStates';
import { useDateFormatter } from 'tg.hooks/useLocale';
import { useProject } from 'tg.hooks/useProject';
import { useMessage } from 'tg.hooks/useSuccessMessage';
import { components } from 'tg.service/apiSchema.generated';
import { useApiMutation, useApiQuery } from 'tg.service/http/useQueryApi';
import { useBranchesService } from 'tg.views/projects/translations/context/services/useBranchesService';

import { GitAdvancedSettings } from 'tg.ee.module/developer/git/GitAdvancedSettings';
import {
  GitProviderType,
  GitRepositoryTarget,
  useGoToGitHub,
} from 'tg.ee.module/developer/git/gitConnect';
import {
  GitHubLink,
  StyledHelp,
} from 'tg.ee.module/developer/git/GitConnectHelp';
import { useDisconnect } from 'tg.ee.module/developer/git/gitDisconnect';
import {
  findGitFormat,
  GIT_FORMATS,
} from 'tg.ee.module/developer/git/gitFormats';
import {
  GIT_SCHEDULES,
  GitPushSchedule,
  GitScheduleHint,
  GitScheduleLabel,
} from 'tg.ee.module/developer/git/gitSchedule';
import {
  GitFilesStatus,
  GitTranslationFiles,
} from 'tg.ee.module/developer/git/GitTranslationFiles';
import {
  confirmPushMethod,
  GitPushMethod,
  GitPushMethodField,
} from 'tg.ee.module/developer/git/GitPushMethodField';
import {
  GitRepositoryField,
  RepositoryOption,
} from 'tg.ee.module/developer/git/GitRepositoryField';
import {
  GitBranchArrow,
  GitTolgeeBranchChip,
} from 'tg.ee.module/developer/git/GitTolgeeBranch';
import { GitWaitingNotice } from 'tg.ee.module/developer/git/GitWaitingNotice';

type RepositoryModel = components['schemas']['GitAvailableRepositoryModel'];
type ConnectionModel = components['schemas']['GitRepositoryConnectionModel'];
type LanguageModel = components['schemas']['LanguageModel'];
type SettingsRequest =
  components['schemas']['GitRepositoryConnectionSettingsRequest'];

const LIST_URL = '/v2/projects/{projectId}/git-repositories';
const DEFAULT_FORMAT = 'generic_structured_json';

type Values = {
  /** Empty until a repository is chosen. Nothing is preselected. */
  repositoryId: number | '';
  accessTokenId?: number;
  gitBranch: string;
  pushMethod: GitPushMethod;
  path: string;
  format: string;
  pushSchedule: GitPushSchedule;
  commitMessage: string;
  languages: string[];
  states: StateType[];
  tagsIn: string[];
  tagsNotIn: string[];
  pushKeys: ConnectionModel['pushKeys'];
};

const StyledContent = styled(DialogContent)`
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

type Props = {
  provider: GitProviderType;
  /** The repositories to choose from. Not used when a connection is edited. */
  repositories: RepositoryModel[];
  languages: LanguageModel[];
  /** The connection to edit. Without it the form connects a repository. */
  connection?: ConnectionModel;
  /** A member's request waits for an owner on GitHub. */
  waiting: boolean;
  /** How many access tokens were added from this form. The Repository list opens after each. */
  tokensAdded: number;
  onBack: () => void;
  onAddToken: () => void;
  onChangeToken: () => void;
  onClose: () => void;
};

export const GitConnectForm = ({
  provider,
  repositories,
  languages,
  connection,
  waiting,
  tokensAdded,
  onBack,
  onAddToken,
  onChangeToken,
  onClose,
}: Props) => {
  const { t } = useTranslate();
  const project = useProject();
  const messaging = useMessage();
  const allLanguages = languages.map((language) => language.tag);
  const [files, setFiles] = useState<GitFilesStatus>({
    ready: false,
    noFiles: false,
  });
  const disconnect = useDisconnect(connection, onClose);

  const createMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories',
    method: 'post',
    invalidatePrefix: LIST_URL,
  });

  const updateMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}',
    method: 'put',
    invalidatePrefix: LIST_URL,
  });

  const defaultRow = connection?.branches.find((b) => !b.tolgeeBranchId);

  const branchMutation = useApiMutation({
    url: '/v2/projects/{projectId}/git-repositories/{connectionId}/branches/{branchMappingId}',
    method: 'put',
    invalidatePrefix: LIST_URL,
  });

  const initialValues: Values = {
    repositoryId: connection?.repositoryId ?? '',
    accessTokenId: connection?.accessToken?.id,
    gitBranch: defaultRow?.gitBranch ?? '',
    pushMethod: defaultRow?.pushMethod ?? 'PULL_REQUEST',
    path: connection?.path ?? '',
    format:
      (connection &&
        findGitFormat(connection.format, connection.structureDelimiter)?.id) ||
      DEFAULT_FORMAT,
    pushSchedule: connection?.pushSchedule ?? 'QUIET',
    commitMessage: connection?.commitMessage ?? 'i18n: update translations',
    // A language that left the project since is not kept: the server would refuse it.
    languages:
      connection?.languages?.filter((tag) => allLanguages.includes(tag)) ??
      allLanguages,
    states: connection?.filterState ?? ['TRANSLATED', 'REVIEWED'],
    tagsIn: connection?.filterTagIn ?? [],
    tagsNotIn: connection?.filterTagNotIn ?? [],
    pushKeys: connection?.pushKeys ?? 'ALL',
  };

  function settingsOf(values: Values): SettingsRequest {
    const format = GIT_FORMATS.find((f) => f.id === values.format)!;
    // A format or a delimiter the list does not offer, set through the API, stays as it is stored.
    const keepsStoredFormat =
      connection !== undefined && values.format === initialValues.format;
    const everyLanguage = allLanguages.every((tag) =>
      values.languages.includes(tag)
    );
    return {
      path: values.path,
      commitMessage: values.commitMessage,
      pushSchedule: values.pushSchedule,
      format: keepsStoredFormat ? connection.format : format.format,
      structureDelimiter: keepsStoredFormat
        ? connection.structureDelimiter ?? ''
        : format.defaultStructureDelimiter ?? '',
      // Every language means "all", so a language added to the project later is pushed too.
      languages: everyLanguage ? undefined : values.languages,
      filterState: values.states,
      filterTagIn: values.tagsIn,
      filterTagNotIn: values.tagsNotIn,
      pushKeys: values.pushKeys,
    };
  }

  /**
   * The push method belongs to the default branch of the repository, not to its settings. The
   * dialog stays open until it is stored: a closed dialog would not show why it failed.
   */
  function saveMethod(
    values: Values,
    onSuccess: () => void,
    onSettled: () => void
  ) {
    const unchanged = values.pushMethod === defaultRow?.pushMethod;
    if (!connection || !defaultRow || unchanged) {
      onSuccess();
      onSettled();
      return;
    }
    branchMutation.mutate(
      {
        path: {
          projectId: project.id,
          connectionId: connection.id,
          branchMappingId: defaultRow.id,
        },
        content: {
          'application/json': {
            gitBranch: defaultRow.gitBranch,
            pushMethod: values.pushMethod,
          },
        },
      },
      { onSuccess, onSettled }
    );
  }

  function save(values: Values, onSettled: () => void) {
    const settings = settingsOf(values);
    if (connection) {
      updateMutation.mutate(
        {
          path: { projectId: project.id, connectionId: connection.id },
          content: { 'application/json': settings },
        },
        {
          onSuccess() {
            const saved = () => {
              onClose();
              messaging.success(
                <T
                  keyName="git_edit_success"
                  defaultValue="Repository settings saved"
                />
              );
            };
            saveMethod(values, saved, onSettled);
          },
          onError: onSettled,
        }
      );
      return;
    }
    createMutation.mutate(
      {
        path: { projectId: project.id },
        content: {
          'application/json': {
            ...settings,
            provider,
            accessTokenId: values.accessTokenId,
            repositoryId: Number(values.repositoryId),
            gitBranch: values.gitBranch,
            pushMethod: values.pushMethod,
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
        onSettled,
      }
    );
  }

  return (
    <Formik<Values>
      initialValues={initialValues}
      validationSchema={Validation.GIT_CONNECT_FORM}
      validateOnBlur={false}
      onSubmit={(values, actions) => {
        const done = () => actions.setSubmitting(false);
        confirmPushMethod(
          provider,
          defaultRow,
          values.pushMethod,
          () => save(values, done),
          done
        );
      }}
    >
      {({ handleSubmit, values }) => (
        <>
          <StyledContent>
            <Fields
              provider={provider}
              repositories={repositories}
              languages={languages}
              connection={connection}
              waiting={waiting}
              tokensAdded={tokensAdded}
              onAddToken={onAddToken}
              onChangeToken={onChangeToken}
              noFiles={files.noFiles}
              onFilesStatusChange={setFiles}
            />
          </StyledContent>
          <DialogActions>
            {connection && (
              <Button
                onClick={disconnect}
                variant="outlined"
                sx={{ mr: 'auto' }}
                data-cy="git-disconnect-button"
              >
                <T keyName="git_disconnect_button" defaultValue="Disconnect" />
              </Button>
            )}
            {!connection && (
              <Button
                onClick={onBack}
                sx={{ mr: 'auto' }}
                data-cy="git-connect-back"
              >
                {t('git_connect_back', 'Back')}
              </Button>
            )}
            <Button onClick={onClose} data-cy="git-connect-cancel">
              {t('global_cancel_button')}
            </Button>
            <LoadingButton
              onClick={() => handleSubmit()}
              color="primary"
              variant="contained"
              loading={createMutation.isLoading || updateMutation.isLoading}
              disabled={!files.ready || values.languages.length === 0}
              data-cy="git-connect-save"
            >
              {connection
                ? t('global_form_save', 'Save')
                : t('git_connect_save', 'Connect')}
            </LoadingButton>
          </DialogActions>
        </>
      )}
    </Formik>
  );
};

type FieldsProps = {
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

const Fields = ({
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
}: FieldsProps) => {
  const project = useProject();
  const gitHub = useGoToGitHub();
  const { values, setFieldValue } = useFormikContext<Values>();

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
              defaultValue="Can't find your repository? <add>Add another access token</add>."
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
              defaultValue="Can't find your repository? <access>Change access on GitHub</access>."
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
        <ChosenRepositoryFields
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

type ChosenRepositoryFieldsProps = {
  repository: GitRepositoryTarget;
  branchOptions: string[];
  branchesFailed: boolean;
  isProtected: boolean;
  languages: LanguageModel[];
  connection?: ConnectionModel;
  noFiles: boolean;
  onFilesStatusChange: (status: GitFilesStatus) => void;
};

/** Everything under the Repository field. It shows once a repository is chosen. */
const ChosenRepositoryFields = ({
  repository,
  branchOptions,
  branchesFailed,
  isProtected,
  languages,
  connection,
  noFiles,
  onFilesStatusChange,
}: ChosenRepositoryFieldsProps) => {
  const { t } = useTranslate();
  const { values, setFieldValue } = useFormikContext<Values>();
  const project = useProject();
  const tolgeeBranches = useBranchesService({ projectId: project.id });
  const defaultTolgeeBranch = tolgeeBranches.default?.name;

  const branchLabel = defaultTolgeeBranch ? (
    <LabelHint
      title={
        connection
          ? t(
              'git_connect_default_branch_hint_edit',
              'Translations from the default Tolgee branch go to this Git branch.'
            )
          : t(
              'git_connect_default_branch_hint',
              'Translations from the default Tolgee branch go to this Git branch. Add more branches after connecting.'
            )
      }
    >
      {t('git_connect_default_branch', 'Default branch')}
    </LabelHint>
  ) : (
    <LabelHint
      title={t(
        'git_connect_branch_hint',
        'Translations go to this Git branch.'
      )}
    >
      {t('git_connect_branch', 'Git branch')}
    </LabelHint>
  );

  const branchSelect = (label: ReactNode) => (
    <Select
      name="gitBranch"
      label={label}
      disabled={Boolean(connection)}
      minHeight={false}
      data-cy="git-connect-branch-select"
    >
      {branchOptions.map((branch) => (
        <MenuItem key={branch} value={branch} data-cy="git-connect-branch-item">
          {branch}
        </MenuItem>
      ))}
    </Select>
  );

  return (
    <>
      <Box display="grid" alignContent="start">
        {defaultTolgeeBranch ? (
          <>
            <StyledInputLabel sx={{ mb: 0.5 }}>{branchLabel}</StyledInputLabel>
            <Box display="flex" alignItems="center" gap={1.5}>
              <GitTolgeeBranchChip name={defaultTolgeeBranch} size="default" />
              <GitBranchArrow />
              <Box flexGrow={1} minWidth={0} display="grid">
                {branchSelect(undefined)}
              </Box>
            </Box>
          </>
        ) : (
          branchSelect(branchLabel)
        )}
        {branchesFailed && (
          <StyledHelp sx={{ mt: 0.5 }} data-cy="git-connect-branches-error">
            {t(
              'git_connect_branches_error',
              'Could not load the branches from {provider, select, GITLAB {GitLab} other {GitHub}}.',
              { provider: repository.provider }
            )}
          </StyledHelp>
        )}
      </Box>

      <Box display="grid" alignContent="start">
        <GitPushMethodField
          value={values.pushMethod}
          onChange={(method) => setFieldValue('pushMethod', method)}
          gitBranch={values.gitBranch}
          isProtected={isProtected}
        />
      </Box>
      <StyledWide>
        <GitTranslationFiles
          key={`${repository.accessTokenId}:${repository.repositoryId}:${values.gitBranch}`}
          repository={repository}
          branch={values.gitBranch}
          detect={!connection}
          onStatusChange={onFilesStatusChange}
        />
      </StyledWide>

      <Select
        name="pushSchedule"
        label={
          <LabelHint
            title={t(
              'git_connect_schedule_hint',
              'A push waits until translations have not changed for 15 minutes, one hour at the latest.'
            )}
          >
            {t('git_connect_schedule', 'Push changes')}
          </LabelHint>
        }
        minHeight={false}
        renderValue={(schedule) => <GitScheduleLabel schedule={schedule} />}
        // As wide as the field, like every other select: the texts wrap inside it.
        MenuProps={{ PaperProps: { sx: { width: 'min-content' } } }}
        data-cy="git-connect-schedule-select"
      >
        {GIT_SCHEDULES.map((schedule) => (
          <MenuItem
            key={schedule}
            value={schedule}
            data-cy="git-connect-schedule-item"
            data-cy-schedule={schedule}
          >
            <Box display="grid" whiteSpace="normal">
              <GitScheduleLabel schedule={schedule} />
              <Typography variant="body2" color="text.secondary">
                <GitScheduleHint schedule={schedule} />
              </Typography>
            </Box>
          </MenuItem>
        ))}
      </Select>

      <Select
        name="pushKeys"
        label={t('git_connect_keys', 'Keys')}
        minHeight={false}
        data-cy="git-connect-keys-select"
      >
        <MenuItem
          value="ALL"
          data-cy="git-connect-keys-item"
          data-cy-keys="ALL"
        >
          {t('git_connect_keys_all', 'Push all keys')}
        </MenuItem>
        <MenuItem
          value="EXISTING"
          disabled={noFiles}
          sx={{ '&.Mui-disabled': { opacity: 1 } }}
          data-cy="git-connect-keys-item"
          data-cy-keys="EXISTING"
        >
          <Box display="grid">
            <Box component="span" color={noFiles ? 'text.disabled' : undefined}>
              {t('git_connect_keys_existing', 'Only update existing keys')}
            </Box>
            {noFiles && (
              <Typography variant="caption" color="text.secondary">
                {t(
                  'git_connect_keys_existing_no_files',
                  'No files at this path yet'
                )}
              </Typography>
            )}
          </Box>
        </MenuItem>
      </Select>

      <StyledWide>
        <GitAdvancedSettings languages={languages} />
      </StyledWide>
    </>
  );
};

type TokenModel = components['schemas']['GitAccessTokenModel'];

/** Names the access token of a connected repository, with the way to replace it. */
const GitTokenInfo = ({
  token,
  onChange,
}: {
  token: TokenModel;
  onChange: () => void;
}) => {
  const formatDate = useDateFormatter();
  const change = (
    <Link
      component="button"
      type="button"
      onClick={onChange}
      sx={{ verticalAlign: 'baseline' }}
      data-cy="git-connect-change-token"
    />
  );
  if (!token.expiresAt) {
    return (
      <T
        keyName="git_connect_token_info"
        defaultValue="Access token: {name} · <change>Change token</change>"
        params={{ name: token.name, change }}
      />
    );
  }
  return (
    <T
      keyName="git_connect_token_info_expiring"
      defaultValue="Access token: {name} · expires {date} · <change>Change token</change>"
      params={{
        name: token.name,
        date: formatDate(token.expiresAt, { dateStyle: 'medium' }),
        change,
      }}
    />
  );
};
